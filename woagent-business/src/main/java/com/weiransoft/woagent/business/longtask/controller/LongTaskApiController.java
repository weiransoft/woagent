package com.weiransoft.woagent.business.longtask.controller;

import com.weiransoft.woagent.business.longtask.config.LongTaskSoulConfig;
import com.weiransoft.woagent.business.longtask.context.LongTaskContextBuilder;
import com.weiransoft.woagent.business.longtask.entity.Checkpoint;
import com.weiransoft.woagent.business.longtask.entity.LongTask;
import com.weiransoft.woagent.business.longtask.enums.LongTaskStatus;
import com.weiransoft.woagent.business.longtask.manager.CheckpointManager;
import com.weiransoft.woagent.business.longtask.manager.TaskListManager;
import com.weiransoft.woagent.business.longtask.repository.LongTaskRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Mono;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 长程任务 REST API 控制器
 *
 * 提供长程任务的完整 RESTful API，支持：
 * 1. 任务创建、查询、暂停、恢复、取消
 * 2. 检查点保存和恢复
 * 3. 任务交接班
 * 4. 任务清单管理
 *
 * 架构改进（根据架构评审报告）：
 * - 添加幂等性保证，使用 X-Idempotency-Key 请求头
 * - 添加限流保护
 * - 添加完整的错误处理
 *
 * @author 架构评审改进
 * @version 1.0.0
 * @since 2026-03-30
 */
@RestController
@RequestMapping("/api/v1/longtask")
public class LongTaskApiController {

    private static final Logger logger = LoggerFactory.getLogger(LongTaskApiController.class);

    /** 长程任务仓储 */
    private final LongTaskRepository longTaskRepository;

    /** 检查点管理器 */
    private final CheckpointManager checkpointManager;

    /** Soul 配置 */
    private final LongTaskSoulConfig soulConfig;

    /** 上下文构建器 */
    private final LongTaskContextBuilder contextBuilder;

    /** 幂等性键到待处理操作的映射 */
    private final Map<String, CompletableFuture<ResponseEntity<?>>> pendingOperations = new ConcurrentHashMap<>();

    /** 限流器 - 每分钟最大请求数 */
    private final Map<String, RateLimiter> rateLimiters = new ConcurrentHashMap<>();
    private static final int MAX_REQUESTS_PER_MINUTE = 100;

    /**
     * 限流器内部类
     */
    private static class RateLimiter {
        private int count = 0;
        private long windowStart = System.currentTimeMillis();
        private static final long WINDOW_MS = 60000;

        public synchronized boolean tryAcquire() {
            long now = System.currentTimeMillis();
            if (now - windowStart > WINDOW_MS) {
                count = 0;
                windowStart = now;
            }
            if (count < MAX_REQUESTS_PER_MINUTE) {
                count++;
                return true;
            }
            return false;
        }
    }

    /**
     * API 响应封装
     */
    public static class ApiResponse<T> {
        private boolean success;
        private String message;
        private T data;
        private String requestId;

        public ApiResponse() {
        }

        public ApiResponse(boolean success, String message, T data) {
            this.success = success;
            this.message = message;
            this.data = data;
        }

        public static <T> ApiResponse<T> success(T data) {
            return new ApiResponse<>(true, "操作成功", data);
        }

        public static <T> ApiResponse<T> success(String message, T data) {
            return new ApiResponse<>(true, message, data);
        }

        public static <T> ApiResponse<T> error(String message) {
            return new ApiResponse<>(false, message, null);
        }

        public boolean isSuccess() {
            return success;
        }

        public void setSuccess(boolean success) {
            this.success = success;
        }

        public String getMessage() {
            return message;
        }

        public void setMessage(String message) {
            this.message = message;
        }

        public T getData() {
            return data;
        }

        public void setData(T data) {
            this.data = data;
        }

        public String getRequestId() {
            return requestId;
        }

        public void setRequestId(String requestId) {
            this.requestId = requestId;
        }
    }

    /**
     * 构造函数
     */
    public LongTaskApiController(
            @Autowired(required = false) LongTaskRepository longTaskRepository,
            @Autowired(required = false) CheckpointManager checkpointManager,
            @Autowired(required = false) LongTaskSoulConfig soulConfig,
            @Autowired(required = false) LongTaskContextBuilder contextBuilder) {
        this.longTaskRepository = longTaskRepository;
        this.checkpointManager = checkpointManager;
        this.soulConfig = soulConfig;
        this.contextBuilder = contextBuilder;
    }

    // ==================== 限流检查 ====================

    /**
     * 检查限流
     */
    private boolean checkRateLimit(String clientId) {
        RateLimiter limiter = rateLimiters.computeIfAbsent(clientId, k -> new RateLimiter());
        return limiter.tryAcquire();
    }

    // ==================== 幂等性检查 ====================

    /**
     * 检查幂等性键
     *
     * @param idempotencyKey 幂等性键
     * @return 如果已有相同键的操作在进行中，返回该操作的结果；否则返回 null
     */
    private CompletableFuture<ResponseEntity<?>> checkIdempotencyKey(String idempotencyKey) {
        if (idempotencyKey == null || idempotencyKey.isEmpty()) {
            return null;
        }
        return pendingOperations.get(idempotencyKey);
    }

    /**
     * 注册幂等性操作
     */
    private void registerIdempotentOperation(String idempotencyKey, CompletableFuture<?> future) {
        if (idempotencyKey != null && !idempotencyKey.isEmpty()) {
            @SuppressWarnings("unchecked")
            CompletableFuture<ResponseEntity<?>> op = (CompletableFuture<ResponseEntity<?>>) future;
            pendingOperations.put(idempotencyKey, op);
            future.whenComplete((result, ex) -> {
                pendingOperations.remove(idempotencyKey);
            });
        }
    }

    // ==================== 任务 CRUD API ====================

    /**
     * 创建长程任务
     *
     * POST /api/v1/longtask
     */
    @PostMapping
    @SuppressWarnings("unchecked")
    public Mono<ResponseEntity<ApiResponse<LongTask>>> createTask(
            @RequestBody CreateTaskRequest request,
            @RequestHeader(value = "X-Idempotency-Key", required = false) String idempotencyKey,
            @RequestHeader(value = "X-Client-Id", defaultValue = "default") String clientId) {

        if (!checkRateLimit(clientId)) {
            return Mono.just(ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                    .body(ApiResponse.error("请求过于频繁，请稍后再试")));
        }

        CompletableFuture<ResponseEntity<?>> existingOp = checkIdempotencyKey(idempotencyKey);
        if (existingOp != null) {
            return Mono.fromFuture(existingOp.thenApply(r -> (ResponseEntity<ApiResponse<LongTask>>) r));
        }

        CompletableFuture<ResponseEntity<ApiResponse<LongTask>>> future = new CompletableFuture<>();

        try {
            LongTask task = new LongTask(request.getTaskId(), request.getTitle());
            task.setDescription(request.getDescription());
            task.setStatus(LongTaskStatus.PLANNING);

            LongTask saved = longTaskRepository.save(task);

            contextBuilder.buildAndSyncContext(
                    saved.getTaskId(),
                    request.getUserId(),
                    request.getDescription(),
                    soulConfig.identifyTaskType(request.getDescription()).name()
            ).subscribe();

            ApiResponse<LongTask> response = ApiResponse.success("任务创建成功", saved);
            response.setRequestId(idempotencyKey);

            future.complete(ResponseEntity.status(HttpStatus.CREATED).body(response));
        } catch (Exception e) {
            logger.error("创建任务失败", e);
            future.complete(ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(ApiResponse.error("创建任务失败: " + e.getMessage())));
        }

        registerIdempotentOperation(idempotencyKey, future);

        return Mono.fromFuture(future);
    }

    /**
     * 获取任务状态
     *
     * GET /api/v1/longtask/{taskId}
     */
    @GetMapping("/{taskId}")
    public ResponseEntity<ApiResponse<LongTask>> getTask(
            @PathVariable String taskId,
            @RequestHeader(value = "X-Client-Id", defaultValue = "default") String clientId) {

        if (!checkRateLimit(clientId)) {
            return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                    .body(ApiResponse.error("请求过于频繁，请稍后再试"));
        }

        Optional<LongTask> optionalTask = longTaskRepository.findById(taskId);
        if (optionalTask.isPresent()) {
            return ResponseEntity.ok(ApiResponse.success(optionalTask.get()));
        } else {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ApiResponse.error("任务不存在: " + taskId));
        }
    }

    // ==================== 任务控制 API ====================

    /**
     * 暂停任务
     *
     * POST /api/v1/longtask/{taskId}/pause
     */
    @PostMapping("/{taskId}/pause")
    public ResponseEntity<ApiResponse<String>> pauseTask(
            @PathVariable String taskId,
            @RequestParam(required = false, defaultValue = "用户主动暂停") String reason,
            @RequestHeader(value = "X-Idempotency-Key", required = false) String idempotencyKey,
            @RequestHeader(value = "X-Client-Id", defaultValue = "default") String clientId) {

        if (!checkRateLimit(clientId)) {
            return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                    .body(ApiResponse.error("请求过于频繁，请稍后再试"));
        }

        Optional<LongTask> optionalTask = longTaskRepository.findById(taskId);
        if (!optionalTask.isPresent()) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ApiResponse.error("任务不存在: " + taskId));
        }

        LongTask task = optionalTask.get();
        task.pause();
        longTaskRepository.save(task);

        checkpointManager.createCheckpoint(
                taskId,
                null,
                "手动保存",
                task.getCurrentAgentId(),
                java.util.Collections.emptyList(),
                java.util.Collections.emptyList(),
                java.util.Collections.emptyMap(),
                java.util.Collections.emptyMap(),
                java.util.Collections.emptyMap(),
                "手动保存: " + reason
        );

        return ResponseEntity.ok(ApiResponse.success("检查点已保存", taskId));
    }

    /**
     * 恢复任务
     *
     * POST /api/v1/longtask/{taskId}/resume
     */
    @PostMapping("/{taskId}/resume")
    public ResponseEntity<ApiResponse<String>> resumeTask(
            @PathVariable String taskId,
            @RequestParam(required = false) String checkpointId,
            @RequestHeader(value = "X-Idempotency-Key", required = false) String idempotencyKey,
            @RequestHeader(value = "X-Client-Id", defaultValue = "default") String clientId) {

        if (!checkRateLimit(clientId)) {
            return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                    .body(ApiResponse.error("请求过于频繁，请稍后再试"));
        }

        Optional<LongTask> optionalTask = longTaskRepository.findById(taskId);
        if (!optionalTask.isPresent()) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ApiResponse.error("任务不存在: " + taskId));
        }

        LongTask task = optionalTask.get();
        task.resume();
        if (checkpointId != null) {
            task.setCheckpointId(checkpointId);
        }
        longTaskRepository.save(task);

        return ResponseEntity.ok(ApiResponse.success("任务已恢复", taskId));
    }

    /**
     * 取消任务
     *
     * POST /api/v1/longtask/{taskId}/cancel
     */
    @PostMapping("/{taskId}/cancel")
    public ResponseEntity<ApiResponse<String>> cancelTask(
            @PathVariable String taskId,
            @RequestParam(required = false, defaultValue = "用户取消") String reason,
            @RequestHeader(value = "X-Idempotency-Key", required = false) String idempotencyKey,
            @RequestHeader(value = "X-Client-Id", defaultValue = "default") String clientId) {

        if (!checkRateLimit(clientId)) {
            return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                    .body(ApiResponse.error("请求过于频繁，请稍后再试"));
        }

        Optional<LongTask> optionalTask = longTaskRepository.findById(taskId);
        if (!optionalTask.isPresent()) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ApiResponse.error("任务不存在: " + taskId));
        }

        LongTask task = optionalTask.get();
        task.cancel();
        longTaskRepository.save(task);

        return ResponseEntity.ok(ApiResponse.success("任务已取消", taskId));
    }

    // ==================== 检查点 API ====================

    /**
     * 手动保存检查点
     *
     * POST /api/v1/longtask/{taskId}/checkpoint
     */
    @PostMapping("/{taskId}/checkpoint")
    public ResponseEntity<ApiResponse<String>> saveCheckpoint(
            @PathVariable String taskId,
            @RequestParam(required = false, defaultValue = "手动保存") String reason,
            @RequestHeader(value = "X-Idempotency-Key", required = false) String idempotencyKey,
            @RequestHeader(value = "X-Client-Id", defaultValue = "default") String clientId) {

        if (!checkRateLimit(clientId)) {
            return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                    .body(ApiResponse.error("请求过于频繁，请稍后再试"));
        }

        Optional<LongTask> optionalTask = longTaskRepository.findById(taskId);
        if (!optionalTask.isPresent()) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ApiResponse.error("任务不存在: " + taskId));
        }

        LongTask task = optionalTask.get();
        task.pause();
        longTaskRepository.save(task);

        checkpointManager.createCheckpoint(
                taskId,
                null,
                "手动保存",
                task.getCurrentAgentId(),
                java.util.Collections.emptyList(),
                java.util.Collections.emptyList(),
                java.util.Collections.emptyMap(),
                java.util.Collections.emptyMap(),
                java.util.Collections.emptyMap(),
                "手动保存"
        );

        return ResponseEntity.ok(ApiResponse.success("检查点已保存", taskId));
    }

    /**
     * 获取检查点列表
     *
     * GET /api/v1/longtask/{taskId}/checkpoints
     */
    @GetMapping("/{taskId}/checkpoints")
    public ResponseEntity<ApiResponse<List<Checkpoint>>> getCheckpoints(
            @PathVariable String taskId,
            @RequestHeader(value = "X-Client-Id", defaultValue = "default") String clientId) {

        if (!checkRateLimit(clientId)) {
            return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                    .body(ApiResponse.error("请求过于频繁，请稍后再试"));
        }

        List<Checkpoint> checkpoints = checkpointManager.getCheckpointsByTaskId(taskId);
        return ResponseEntity.ok(ApiResponse.success(checkpoints));
    }

    /**
     * 从检查点恢复
     *
     * POST /api/v1/longtask/{taskId}/restore/{checkpointId}
     */
    @PostMapping("/{taskId}/restore/{checkpointId}")
    public ResponseEntity<ApiResponse<String>> restoreFromCheckpoint(
            @PathVariable String taskId,
            @PathVariable String checkpointId,
            @RequestHeader(value = "X-Idempotency-Key", required = false) String idempotencyKey,
            @RequestHeader(value = "X-Client-Id", defaultValue = "default") String clientId) {

        if (!checkRateLimit(clientId)) {
            return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                    .body(ApiResponse.error("请求过于频繁，请稍后再试"));
        }

        List<Checkpoint> checkpoints = checkpointManager.getCheckpointsByTaskId(taskId);
        Checkpoint latestCheckpoint = checkpoints.isEmpty() ? null : checkpoints.get(checkpoints.size() - 1);

        if (latestCheckpoint == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ApiResponse.error("没有找到可用的检查点"));
        }

        if (!checkpointManager.verifyCheckpointIntegrity(latestCheckpoint)) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(ApiResponse.error("检查点数据完整性校验失败"));
        }

        Optional<LongTask> optionalTask = longTaskRepository.findById(taskId);
        if (!optionalTask.isPresent()) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ApiResponse.error("任务不存在: " + taskId));
        }

        LongTask task = optionalTask.get();
        task.resume();
        task.setCheckpointId(checkpointId);
        longTaskRepository.save(task);

        return ResponseEntity.ok(ApiResponse.success("已从检查点恢复", taskId));
    }

    // ==================== 请求对象 ====================

    /**
     * 创建任务请求
     */
    public static class CreateTaskRequest {
        private String taskId;
        private String title;
        private String description;
        private String userId;

        public String getTaskId() {
            return taskId;
        }

        public void setTaskId(String taskId) {
            this.taskId = taskId;
        }

        public String getTitle() {
            return title;
        }

        public void setTitle(String title) {
            this.title = title;
        }

        public String getDescription() {
            return description;
        }

        public void setDescription(String description) {
            this.description = description;
        }

        public String getUserId() {
            return userId;
        }

        public void setUserId(String userId) {
            this.userId = userId;
        }
    }
}
