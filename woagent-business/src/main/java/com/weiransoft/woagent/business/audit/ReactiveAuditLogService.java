package com.weiransoft.woagent.business.audit;

import com.weiransoft.woagent.core.entity.AuditLogEntity;
import com.weiransoft.woagent.core.entity.r2dbc.AuditLogEntityR2dbc;
import com.weiransoft.woagent.core.repository.r2dbc.ReactiveAuditLogRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * 审计日志响应式服务
 * 在高频写路径上提供非阻塞访问，批量写入优化
 *
 * 与同步 AuditLogService 并存，可通过配置切换
 *
 * 设计原则：
 * 1. 所有写方法使用 Mono.fromCallable 克隆入参，避免污染调用方对象（C-4）
 * 2. 审计失败日志使用 error 级别，触发监控告警（M-4）
 * 3. 批量操作启用事务边界保证原子性（M-5）
 * 4. markMultipleAsRead 自动切分批处理避免超出 SQL 参数上限（M-6）
 */
@Service
@ConditionalOnBean(ReactiveAuditLogRepository.class)
public class ReactiveAuditLogService {

    private static final Logger logger = LoggerFactory.getLogger(ReactiveAuditLogService.class);

    /**
     * 批量写入阈值
     */
    private static final int BATCH_SIZE = 50;

    /**
     * markMultipleAsRead 单批最大 ID 数
     * 远低于 PostgreSQL 32767 的参数上限，留有余量
     */
    private static final int MARK_READ_BATCH_SIZE = 500;

    private final ReactiveAuditLogRepository reactiveRepository;

    public ReactiveAuditLogService(ReactiveAuditLogRepository reactiveRepository) {
        this.reactiveRepository = reactiveRepository;
    }

    /**
     * 异步记录审计日志（响应式）
     * 使用 Mono.fromCallable 包装同步副作用，避免污染入参对象（C-4）
     *
     * @param log 审计日志实体
     * @return Mono<AuditLogEntity> 保存后的日志实体
     */
    public Mono<AuditLogEntity> logAsync(AuditLogEntity log) {
        if (log == null) {
            return Mono.error(new IllegalArgumentException("log must not be null"));
        }
        return Mono.fromCallable(() -> prepareForPersist(log))
                .map(AuditLogEntityR2dbc::fromJpa)
                .doOnNext(AuditLogEntityR2dbc::applyAuditTimestamps)
                .flatMap(reactiveRepository::save)
                .map(AuditLogEntityR2dbc::toJpa)
                .doOnSuccess(saved -> {
                    if (saved != null) {
                        logger.debug("审计日志已记录：userId={}, action={}, resource={}",
                            saved.getUserId(), saved.getAction(), saved.getResource());
                    }
                })
                .doOnError(error -> {
                    // 审计日志丢失意味着合规漏洞，使用 error 级别触发告警（M-4）
                    logger.error("审计日志异步保存失败: userId={}, action={}, resource={}, error={}",
                        log.getUserId(), log.getAction(), log.getResource(), error.getMessage(), error);
                });
    }

    /**
     * 准备持久化实体（防御性克隆 + ID/时间戳注入）
     * 提取为独立方法，便于测试和复用
     *
     * @param source 原始审计日志实体
     * @return 准备写入数据库的实体副本
     */
    private AuditLogEntity prepareForPersist(AuditLogEntity source) {
        AuditLogEntity copy = cloneAuditLog(source);
        if (copy.getLogId() == null || copy.getLogId().isEmpty()) {
            copy.setLogId(UUID.randomUUID().toString());
        }
        if (copy.getTimestamp() == null) {
            copy.setTimestamp(Instant.now());
        }
        return copy;
    }

    /**
     * 深拷贝 AuditLogEntity 实体
     *
     * @param source 原始实体
     * @return 实体副本
     */
    private AuditLogEntity cloneAuditLog(AuditLogEntity source) {
        AuditLogEntity copy = new AuditLogEntity();
        copy.setLogId(source.getLogId());
        copy.setUserId(source.getUserId());
        copy.setAction(source.getAction());
        copy.setResource(source.getResource());
        copy.setGranted(source.isGranted());
        copy.setReason(source.getReason());
        copy.setTimestamp(source.getTimestamp());
        copy.setIpAddress(source.getIpAddress());
        copy.setUserAgent(source.getUserAgent());
        copy.setWorkspaceId(source.getWorkspaceId());
        copy.setSessionId(source.getSessionId());
        copy.setRequestId(source.getRequestId());
        copy.setDetails(source.getDetails());
        copy.setRiskLevel(source.getRiskLevel());
        copy.setSourceSystem(source.getSourceSystem());
        copy.setEventType(source.getEventType());
        copy.setObjectType(source.getObjectType());
        copy.setObjectId(source.getObjectId());
        copy.setBeforeData(source.getBeforeData());
        copy.setAfterData(source.getAfterData());
        copy.setDurationMs(source.getDurationMs());
        copy.setStatusCode(source.getStatusCode());
        copy.setErrorMessage(source.getErrorMessage());
        copy.setClientInfo(source.getClientInfo());
        copy.setLocation(source.getLocation());
        copy.setDeviceFingerprint(source.getDeviceFingerprint());
        copy.setIsRead(source.getIsRead());
        copy.setTags(source.getTags());
        copy.setExtraData(source.getExtraData());
        return copy;
    }

    /**
     * 记录单条审计日志（便捷方法）
     * 根据 granted 自动选择 granted / denied 工厂方法创建实体，再调用 logAsync 持久化
     *
     * @param actorId  用户 ID
     * @param action   操作类型
     * @param resource 资源标识
     * @param granted  是否授权成功
     * @return 保存后的审计日志实体
     */
    public Mono<AuditLogEntity> record(String actorId, String action, String resource, boolean granted) {
        if (action == null || action.isEmpty()) {
            return Mono.error(new IllegalArgumentException("action must not be null or empty"));
        }
        AuditLogEntity log = granted
                ? AuditLogEntity.granted(actorId, action, resource)
                : AuditLogEntity.denied(actorId, action, resource, null);
        return logAsync(log);
    }

    /**
     * 记录用户操作审计日志
     *
     * @param actorId     用户 ID
     * @param action      操作类型
     * @param resource    资源标识
     * @param workspaceId 工作空间 ID
     * @return 保存后的审计日志实体
     */
    public Mono<AuditLogEntity> recordUserOperation(String actorId, String action, String resource, String workspaceId) {
        if (action == null || action.isEmpty()) {
            return Mono.error(new IllegalArgumentException("action must not be null or empty"));
        }
        return logAsync(AuditLogEntity.userOperation(actorId, action, resource, workspaceId));
    }

    /**
     * 记录系统事件审计日志
     *
     * @param action       操作类型
     * @param resource     资源标识
     * @param sourceSystem 来源系统
     * @return 保存后的审计日志实体
     */
    public Mono<AuditLogEntity> recordSystemEvent(String action, String resource, String sourceSystem) {
        if (action == null || action.isEmpty()) {
            return Mono.error(new IllegalArgumentException("action must not be null or empty"));
        }
        return logAsync(AuditLogEntity.systemEvent(action, resource, sourceSystem));
    }

    /**
     * 记录错误事件审计日志（高风险）
     *
     * @param actorId    用户 ID（可空）
     * @param action     操作类型
     * @param resource   资源标识
     * @param errorMsg   错误信息
     * @return 保存后的审计日志实体
     */
    public Mono<AuditLogEntity> recordErrorEvent(String actorId, String action, String resource, String errorMsg) {
        if (action == null || action.isEmpty()) {
            return Mono.error(new IllegalArgumentException("action must not be null or empty"));
        }
        return logAsync(AuditLogEntity.errorEvent(actorId, action, resource, errorMsg));
    }

    /**
     * 批量记录审计日志
     * 返回实际保存的实体流，与设计文档 1.4.4 的 batchRecord 签名对齐
     * 启用事务边界保证单批次原子性（M-5）
     *
     * @param events 审计日志列表
     * @return 已保存的审计日志实体 Flux
     */
    @Transactional
    public Flux<AuditLogEntity> batchRecord(List<AuditLogEntity> events) {
        if (events == null) {
            return Flux.error(new IllegalArgumentException("events must not be null"));
        }
        if (events.isEmpty()) {
            return Flux.empty();
        }
        return Flux.fromIterable(events)
                .map(this::prepareForPersist)
                .map(AuditLogEntityR2dbc::fromJpa)
                .doOnNext(AuditLogEntityR2dbc::applyAuditTimestamps)
                .buffer(BATCH_SIZE)
                .flatMap(batch -> reactiveRepository.batchInsert(batch).collectList())
                .flatMapIterable(list -> list)
                .map(AuditLogEntityR2dbc::toJpa)
                .doOnComplete(() -> logger.info("批量审计日志保存完成: {}条", events.size()))
                .doOnError(error -> logger.error("批量审计日志保存失败: {}", error.getMessage(), error));
    }

    /**
     * 批量异步记录审计日志
     * 使用 Flux.buffer 实现批量插入优化，提升吞吐量
     * 启用事务边界保证单批次原子性（M-5）
     *
     * 注意：返回值是实际写入数据库的记录数（来自底层 saveAll 的 emit 计数），
     * 而非输入列表大小。某些数据库驱动在批写入时若发生部分失败会触发 onError，
     * 本方法通过 .count() 仅在所有元素都成功 save 后才发出信号。
     *
     * @param logs 审计日志列表
     * @return 包含已保存日志数量的 Mono
     */
    @Transactional
    public Mono<Long> logBatch(List<AuditLogEntity> logs) {
        if (logs == null) {
            return Mono.error(new IllegalArgumentException("logs must not be null"));
        }
        if (logs.isEmpty()) {
            return Mono.just(0L);
        }
        return Flux.fromIterable(logs)
                .map(this::prepareForPersist)
                .map(AuditLogEntityR2dbc::fromJpa)
                .doOnNext(AuditLogEntityR2dbc::applyAuditTimestamps)
                .buffer(BATCH_SIZE)
                .flatMap(batch -> reactiveRepository.saveAll(batch))
                .count()
                .doOnSuccess(total -> logger.info("批量审计日志保存完成: savedCount={}", total))
                .doOnError(error -> logger.error("批量审计日志保存失败: {}", error.getMessage(), error));
    }

    /**
     * 根据 ID 查询
     */
    public Mono<AuditLogEntity> findById(String logId) {
        if (logId == null || logId.isEmpty()) {
            return Mono.error(new IllegalArgumentException("logId must not be null or empty"));
        }
        return reactiveRepository.findById(logId)
                .map(AuditLogEntityR2dbc::toJpa);
    }

    /**
     * 根据用户 ID 查询
     */
    public Flux<AuditLogEntity> findByUserId(String userId) {
        if (userId == null || userId.isEmpty()) {
            return Flux.error(new IllegalArgumentException("userId must not be null or empty"));
        }
        return reactiveRepository.findByUserId(userId)
                .map(AuditLogEntityR2dbc::toJpa);
    }

    /**
     * 根据用户 ID 分页查询
     * 分页参数直接透传至 SQL 的 LIMIT/OFFSET，避免全表加载
     *
     * @param userId 用户 ID
     * @param page   页码（0-based）
     * @param size   每页条数
     * @return 审计日志 Flux
     */
    public Flux<AuditLogEntity> findByUserId(String userId, int page, int size) {
        if (userId == null || userId.isEmpty()) {
            return Flux.error(new IllegalArgumentException("userId must not be null or empty"));
        }
        if (page < 0) {
            return Flux.error(new IllegalArgumentException("page must be >= 0"));
        }
        if (size <= 0) {
            return Flux.error(new IllegalArgumentException("size must be > 0"));
        }
        long offset = (long) page * size;
        return reactiveRepository.findByUserIdOrderByTimestampDesc(userId, size, offset)
                .map(AuditLogEntityR2dbc::toJpa);
    }

    /**
     * 根据时间范围查询
     */
    public Flux<AuditLogEntity> findByTimeRange(Instant start, Instant end) {
        if (start == null || end == null) {
            return Flux.error(new IllegalArgumentException("start and end must not be null"));
        }
        return reactiveRepository.findByTimestampBetweenOrderByTimestampDesc(start, end)
                .map(AuditLogEntityR2dbc::toJpa);
    }

    /**
     * 根据工作空间 ID 和时间范围查询
     *
     * @param workspaceId 工作空间 ID
     * @param start       起始时间
     * @param end         结束时间
     * @return 审计日志 Flux
     */
    public Flux<AuditLogEntity> findByWorkspaceIdAndTimeRange(String workspaceId, Instant start, Instant end) {
        if (workspaceId == null || workspaceId.isEmpty()) {
            return Flux.error(new IllegalArgumentException("workspaceId must not be null or empty"));
        }
        if (start == null || end == null) {
            return Flux.error(new IllegalArgumentException("start and end must not be null"));
        }
        return reactiveRepository.findByWorkspaceIdAndTimestampBetween(workspaceId, start, end)
                .map(AuditLogEntityR2dbc::toJpa);
    }

    /**
     * 根据操作类型和时间范围查询
     *
     * @param action 操作类型
     * @param start  起始时间
     * @param end    结束时间
     * @return 审计日志 Flux
     */
    public Flux<AuditLogEntity> findByActionAndTimeRange(String action, Instant start, Instant end) {
        if (action == null || action.isEmpty()) {
            return Flux.error(new IllegalArgumentException("action must not be null or empty"));
        }
        if (start == null || end == null) {
            return Flux.error(new IllegalArgumentException("start and end must not be null"));
        }
        return reactiveRepository.findByActionAndTimestampBetween(action, start, end)
                .map(AuditLogEntityR2dbc::toJpa);
    }

    /**
     * 查询授权失败的日志
     */
    public Flux<AuditLogEntity> findDeniedLogs() {
        return reactiveRepository.findDeniedLogs()
                .map(AuditLogEntityR2dbc::toJpa);
    }

    /**
     * 查询高风险日志
     */
    public Flux<AuditLogEntity> findHighRiskLogs() {
        return reactiveRepository.findHighRiskLogs()
                .map(AuditLogEntityR2dbc::toJpa);
    }

    /**
     * 查询最近的审计日志
     */
    public Flux<AuditLogEntity> findRecentLogs(int limit) {
        if (limit <= 0) {
            return Flux.error(new IllegalArgumentException("limit must be positive"));
        }
        return reactiveRepository.findRecentLogs(limit)
                .map(AuditLogEntityR2dbc::toJpa);
    }

    /**
     * 多条件搜索
     */
    public Flux<AuditLogEntity> searchLogs(String userId, String action, Boolean granted,
                                            Instant start, Instant end) {
        return reactiveRepository.searchLogs(userId, action, granted, start, end)
                .map(AuditLogEntityR2dbc::toJpa);
    }

    /**
     * 标记日志为已读
     */
    public Mono<Integer> markAsRead(String logId) {
        if (logId == null || logId.isEmpty()) {
            return Mono.error(new IllegalArgumentException("logId must not be null or empty"));
        }
        return reactiveRepository.markAsRead(logId)
                .doOnSuccess(count -> logger.debug("标记审计日志已读: logId={}, count={}", logId, count));
    }

    /**
     * 批量标记日志为已读
     * 自动切分批处理避免超出 SQL 参数上限（M-6）
     * 单批最大 MARK_READ_BATCH_SIZE（500）条，低于 PostgreSQL 32767 上限
     *
     * @param logIds 日志 ID 列表
     * @return 已标记的总数
     */
    public Mono<Integer> markMultipleAsRead(List<String> logIds) {
        if (logIds == null || logIds.isEmpty()) {
            return Mono.just(0);
        }
        return Flux.fromIterable(logIds)
                .buffer(MARK_READ_BATCH_SIZE)
                .flatMap(batch -> reactiveRepository.markMultipleAsRead(batch))
                .reduce(0, Integer::sum)
                .doOnSuccess(count -> logger.info("批量标记审计日志已读: total={}, inputCount={}", count, logIds.size()))
                .doOnError(error -> logger.error("批量标记审计日志已读失败: inputCount={}, error={}",
                    logIds.size(), error.getMessage(), error));
    }

    /**
     * 删除指定时间之前的日志
     */
    public Mono<Long> deleteBefore(Instant before) {
        if (before == null) {
            return Mono.error(new IllegalArgumentException("before must not be null"));
        }
        return reactiveRepository.deleteByTimestampBefore(before)
                .doOnSuccess(count -> logger.info("清理过期审计日志: before={}, count={}", before, count));
    }

    /**
     * 清理指定截止时间之前的日志
     * 与 deleteBefore 语义一致，使用设计文档约定命名 cleanupOlderThan
     *
     * @param cutoffTime 截止时间
     * @return 删除数量
     */
    public Mono<Long> cleanupOlderThan(Instant cutoffTime) {
        if (cutoffTime == null) {
            return Mono.error(new IllegalArgumentException("cutoffTime must not be null"));
        }
        return reactiveRepository.deleteOlderThan(cutoffTime)
                .doOnSuccess(count -> logger.info("清理过期审计日志: cutoffTime={}, count={}", cutoffTime, count));
    }

    /**
     * 统计授权失败日志数量
     */
    public Mono<Long> countDeniedLogs() {
        return reactiveRepository.countDeniedLogs();
    }

    /**
     * 统计 HIGH / CRITICAL 风险等级自某时刻起的日志数量
     *
     * @param start 起始时间
     * @return 数量
     */
    public Mono<Long> countHighRiskSince(Instant start) {
        if (start == null) {
            return Mono.error(new IllegalArgumentException("start must not be null"));
        }
        return reactiveRepository.countHighRiskSince(start)
                .doOnSuccess(count -> logger.debug("统计高风险日志数量: start={}, count={}", start, count));
    }

    /**
     * 统计时间范围内日志数量
     */
    public Mono<Long> countByTimeRange(Instant start, Instant end) {
        if (start == null || end == null) {
            return Mono.error(new IllegalArgumentException("start and end must not be null"));
        }
        return reactiveRepository.countByTimestampBetween(start, end);
    }
}
