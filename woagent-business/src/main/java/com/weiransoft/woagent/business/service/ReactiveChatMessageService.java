package com.weiransoft.woagent.business.service;

import com.weiransoft.woagent.core.entity.ChatMessageEntity;
import com.weiransoft.woagent.core.entity.r2dbc.ChatMessageEntityR2dbc;
import com.weiransoft.woagent.core.repository.r2dbc.ReactiveChatMessageRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.Instant;

/**
 * 响应式聊天消息服务
 * 
 * 使用 R2DBC 实现非阻塞的数据库操作，适用于高频写入场景
 * 
 * 特性：
 * - 完全响应式编程（Reactor Mono/Flux）
 * - 非阻塞 I/O
 * - 支持背压
 * - 与 JPA 版本共存，提供转换方法
 * 
 * @author WoAgent Team
 * @since 2026-06-13
 */
@Service
@ConditionalOnBean(ReactiveChatMessageRepository.class)
public class ReactiveChatMessageService {

    private static final Logger logger = LoggerFactory.getLogger(ReactiveChatMessageService.class);

    private final ReactiveChatMessageRepository reactiveRepository;

    /**
     * 构造方法
     * 
     * @param reactiveRepository 响应式聊天消息仓库
     */
    public ReactiveChatMessageService(ReactiveChatMessageRepository reactiveRepository) {
        this.reactiveRepository = reactiveRepository;
    }

    /**
     * 保存消息（响应式）
     * 
     * @param entity JPA 消息实体
     * @return 保存后的 JPA 消息实体（包含生成的 ID）
     */
    public Mono<ChatMessageEntity> save(ChatMessageEntity entity) {
        return Mono.just(entity)
                .map(ChatMessageEntityR2dbc::fromJpa)
                .flatMap(reactiveRepository::save)
                .map(ChatMessageEntityR2dbc::toJpa)
                .doOnSuccess(saved -> logger.debug("保存聊天消息: {}", saved.getMessageId()))
                .doOnError(error -> logger.error("保存聊天消息失败: {}", error.getMessage()));
    }

    /**
     * 根据消息 ID 查询
     * 
     * @param messageId 消息 ID
     * @return 消息实体
     */
    public Mono<ChatMessageEntity> findById(String messageId) {
        return reactiveRepository.findById(messageId)
                .map(ChatMessageEntityR2dbc::toJpa)
                .doOnSuccess(entity -> logger.debug("查询消息 {}: {}", messageId, entity != null))
                .doOnError(error -> logger.error("查询消息失败 {}: {}", messageId, error.getMessage()));
    }

    /**
     * 根据运行 ID 查询消息（按时间戳排序）
     * 
     * @param runId 运行 ID
     * @return 消息列表（响应式流）
     */
    public Flux<ChatMessageEntity> findByRunIdOrderByTimestampAsc(String runId) {
        return reactiveRepository.findByRunIdOrderByTimestampAsc(runId)
                .map(ChatMessageEntityR2dbc::toJpa)
                .doOnComplete(() -> logger.debug("查询运行 {} 的消息完成", runId))
                .doOnError(error -> logger.error("查询运行 {} 的消息失败: {}", runId, error.getMessage()));
    }

    /**
     * 根据任务 ID 查询消息（按时间戳排序）
     * 
     * @param taskId 任务 ID
     * @return 消息列表（响应式流）
     */
    public Flux<ChatMessageEntity> findByTaskIdOrderByTimestampAsc(String taskId) {
        return reactiveRepository.findByTaskIdOrderByTimestampAsc(taskId)
                .map(ChatMessageEntityR2dbc::toJpa)
                .doOnComplete(() -> logger.debug("查询任务 {} 的消息完成", taskId))
                .doOnError(error -> logger.error("查询任务 {} 的消息失败: {}", taskId, error.getMessage()));
    }

    /**
     * 根据消息类型查询
     * 
     * @param messageType 消息类型
     * @return 消息列表（响应式流）
     */
    public Flux<ChatMessageEntity> findByMessageType(String messageType) {
        return reactiveRepository.findByMessageType(messageType)
                .map(ChatMessageEntityR2dbc::toJpa)
                .doOnComplete(() -> logger.debug("查询类型 {} 的消息完成", messageType))
                .doOnError(error -> logger.error("查询类型 {} 的消息失败: {}", messageType, error.getMessage()));
    }

    /**
     * 根据工作空间 ID 查询消息
     * 
     * @param workspaceId 工作空间 ID
     * @return 消息列表（响应式流）
     */
    public Flux<ChatMessageEntity> findByWorkspaceId(String workspaceId) {
        return reactiveRepository.findByWorkspaceId(workspaceId)
                .map(ChatMessageEntityR2dbc::toJpa)
                .doOnComplete(() -> logger.debug("查询工作空间 {} 的消息完成", workspaceId))
                .doOnError(error -> logger.error("查询工作空间 {} 的消息失败: {}", workspaceId, error.getMessage()));
    }

    /**
     * 根据会话 ID 查询消息
     * 
     * @param conversationId 会话 ID
     * @return 消息列表（响应式流）
     */
    public Flux<ChatMessageEntity> findByConversationId(String conversationId) {
        return reactiveRepository.findByConversationId(conversationId)
                .map(ChatMessageEntityR2dbc::toJpa)
                .doOnComplete(() -> logger.debug("查询会话 {} 的消息完成", conversationId))
                .doOnError(error -> logger.error("查询会话 {} 的消息失败: {}", conversationId, error.getMessage()));
    }

    /**
     * 查询未读消息
     * 
     * @return 未读消息列表（响应式流）
     */
    public Flux<ChatMessageEntity> findUnreadMessages() {
        return reactiveRepository.findUnreadMessages()
                .map(ChatMessageEntityR2dbc::toJpa)
                .doOnComplete(() -> logger.debug("查询未读消息完成"))
                .doOnError(error -> logger.error("查询未读消息失败: {}", error.getMessage()));
    }

    /**
     * 根据时间范围查询消息
     * 
     * @param startTime 开始时间
     * @param endTime 结束时间
     * @return 消息列表（响应式流）
     */
    public Flux<ChatMessageEntity> findByTimestampBetween(Instant startTime, Instant endTime) {
        return reactiveRepository.findByTimestampBetween(startTime, endTime)
                .map(ChatMessageEntityR2dbc::toJpa)
                .doOnComplete(() -> logger.debug("查询时间范围消息完成"))
                .doOnError(error -> logger.error("查询时间范围消息失败: {}", error.getMessage()));
    }

    /**
     * 标记消息为已读
     * 
     * @param messageId 消息 ID
     * @return 更新的记录数
     */
    public Mono<Integer> markAsRead(String messageId) {
        return reactiveRepository.markAsRead(messageId)
                .doOnSuccess(count -> logger.debug("标记消息 {} 为已读，更新 {} 条", messageId, count))
                .doOnError(error -> logger.error("标记消息为已读失败 {}: {}", messageId, error.getMessage()));
    }

    /**
     * 批量标记为已读（根据运行 ID）
     * 
     * @param runId 运行 ID
     * @return 更新的记录数
     */
    public Mono<Integer> markAllAsReadByRunId(String runId) {
        return reactiveRepository.markAllAsReadByRunId(runId)
                .doOnSuccess(count -> logger.debug("标记运行 {} 的所有消息为已读，更新 {} 条", runId, count))
                .doOnError(error -> logger.error("批量标记为已读失败 {}: {}", runId, error.getMessage()));
    }

    /**
     * 统计消息数量（按运行 ID）
     * 
     * @param runId 运行 ID
     * @return 消息数量
     */
    public Mono<Long> countByRunId(String runId) {
        return reactiveRepository.countByRunId(runId)
                .doOnSuccess(count -> logger.debug("运行 {} 的消息数量: {}", runId, count))
                .doOnError(error -> logger.error("统计消息数量失败 {}: {}", runId, error.getMessage()));
    }

    /**
     * 统计未读消息数量
     * 
     * @return 未读消息数量
     */
    public Mono<Long> countUnreadMessages() {
        return reactiveRepository.countUnreadMessages()
                .doOnSuccess(count -> logger.debug("未读消息数量: {}", count))
                .doOnError(error -> logger.error("统计未读消息数量失败: {}", error.getMessage()));
    }

    /**
     * 删除指定运行 ID 的所有消息
     * 
     * @param runId 运行 ID
     * @return 删除的记录数
     */
    public Mono<Integer> deleteByRunId(String runId) {
        return reactiveRepository.deleteByRunId(runId)
                .doOnSuccess(count -> logger.debug("删除运行 {} 的消息，共 {} 条", runId, count))
                .doOnError(error -> logger.error("删除消息失败 {}: {}", runId, error.getMessage()));
    }

    /**
     * 删除指定任务 ID 的所有消息
     * 
     * @param taskId 任务 ID
     * @return 删除的记录数
     */
    public Mono<Integer> deleteByTaskId(String taskId) {
        return reactiveRepository.deleteByTaskId(taskId)
                .doOnSuccess(count -> logger.debug("删除任务 {} 的消息，共 {} 条", taskId, count))
                .doOnError(error -> logger.error("删除消息失败 {}: {}", taskId, error.getMessage()));
    }

    /**
     * 清理过期消息（保留最近 N 天）
     * 
     * @param cutoffTime 截止时间
     * @return 删除的记录数
     */
    public Mono<Integer> deleteOlderThan(Instant cutoffTime) {
        return reactiveRepository.deleteOlderThan(cutoffTime)
                .doOnSuccess(count -> logger.debug("清理过期消息，删除 {} 条", count))
                .doOnError(error -> logger.error("清理过期消息失败: {}", error.getMessage()));
    }

    /**
     * 批量保存消息
     * 
     * @param entities 消息实体列表
     * @return 保存后的消息实体列表（响应式流）
     */
    public Flux<ChatMessageEntity> saveAll(Iterable<ChatMessageEntity> entities) {
        return Flux.fromIterable(entities)
                .map(ChatMessageEntityR2dbc::fromJpa)
                .flatMap(reactiveRepository::save)
                .map(ChatMessageEntityR2dbc::toJpa)
                .doOnComplete(() -> logger.debug("批量保存消息完成"))
                .doOnError(error -> logger.error("批量保存消息失败: {}", error.getMessage()));
    }

    /**
     * 根据消息 ID 删除
     * 
     * @param messageId 消息 ID
     * @return 是否删除成功
     */
    public Mono<Boolean> deleteById(String messageId) {
        return reactiveRepository.deleteById(messageId)
                .then(Mono.just(true))
                .doOnSuccess(success -> logger.debug("删除消息 {}", messageId))
                .doOnError(error -> logger.error("删除消息失败 {}: {}", messageId, error.getMessage()));
    }

    /**
     * 检查消息是否存在
     * 
     * @param messageId 消息 ID
     * @return 是否存在
     */
    public Mono<Boolean> existsById(String messageId) {
        return reactiveRepository.existsById(messageId)
                .doOnSuccess(exists -> logger.debug("消息 {} 存在: {}", messageId, exists))
                .doOnError(error -> logger.error("检查消息存在失败 {}: {}", messageId, error.getMessage()));
    }
}
