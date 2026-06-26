package com.weiransoft.woagent.core.repository.r2dbc;

import com.weiransoft.woagent.core.entity.r2dbc.ChatMessageEntityR2dbc;
import org.springframework.data.r2dbc.repository.R2dbcRepository;
import org.springframework.data.r2dbc.repository.Query;
import org.springframework.stereotype.Repository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.Instant;

/**
 * 聊天消息响应式仓库（R2DBC）
 * 
 * 提供非阻塞的数据库访问，适用于高频写入场景
 * 
 * 特性：
 * - 响应式流（Reactor Mono/Flux）
 * - 非阻塞 I/O
 * - 支持背压
 * 
 * @author WoAgent Team
 * @since 2026-06-13
 */
@Repository
public interface ReactiveChatMessageRepository extends R2dbcRepository<ChatMessageEntityR2dbc, String> {

    /**
     * 根据运行 ID 查询消息（按时间戳排序）
     */
    @Query("SELECT * FROM chat_messages WHERE run_id = :runId ORDER BY timestamp ASC")
    Flux<ChatMessageEntityR2dbc> findByRunIdOrderByTimestampAsc(String runId);

    /**
     * 根据任务 ID 查询消息（按时间戳排序）
     */
    @Query("SELECT * FROM chat_messages WHERE task_id = :taskId ORDER BY timestamp ASC")
    Flux<ChatMessageEntityR2dbc> findByTaskIdOrderByTimestampAsc(String taskId);

    /**
     * 根据消息类型查询
     */
    @Query("SELECT * FROM chat_messages WHERE message_type = :messageType ORDER BY timestamp DESC")
    Flux<ChatMessageEntityR2dbc> findByMessageType(String messageType);

    /**
     * 根据工作空间 ID 查询消息
     */
    @Query("SELECT * FROM chat_messages WHERE workspace_id = :workspaceId ORDER BY timestamp DESC")
    Flux<ChatMessageEntityR2dbc> findByWorkspaceId(String workspaceId);

    /**
     * 根据会话 ID 查询消息
     */
    @Query("SELECT * FROM chat_messages WHERE conversation_id = :conversationId ORDER BY timestamp ASC")
    Flux<ChatMessageEntityR2dbc> findByConversationId(String conversationId);

    /**
     * 查询未读消息
     */
    @Query("SELECT * FROM chat_messages WHERE is_read = false ORDER BY timestamp DESC")
    Flux<ChatMessageEntityR2dbc> findUnreadMessages();

    /**
     * 根据时间范围查询消息
     */
    @Query("SELECT * FROM chat_messages WHERE timestamp BETWEEN :startTime AND :endTime ORDER BY timestamp ASC")
    Flux<ChatMessageEntityR2dbc> findByTimestampBetween(Instant startTime, Instant endTime);

    /**
     * 标记消息为已读
     */
    @Query("UPDATE chat_messages SET is_read = true WHERE message_id = :messageId")
    Mono<Integer> markAsRead(String messageId);

    /**
     * 批量标记为已读
     */
    @Query("UPDATE chat_messages SET is_read = true WHERE run_id = :runId AND is_read = false")
    Mono<Integer> markAllAsReadByRunId(String runId);

    /**
     * 统计消息数量（按运行 ID）
     */
    @Query("SELECT COUNT(*) FROM chat_messages WHERE run_id = :runId")
    Mono<Long> countByRunId(String runId);

    /**
     * 统计未读消息数量
     */
    @Query("SELECT COUNT(*) FROM chat_messages WHERE is_read = false")
    Mono<Long> countUnreadMessages();

    /**
     * 删除指定运行 ID 的所有消息
     */
    @Query("DELETE FROM chat_messages WHERE run_id = :runId")
    Mono<Integer> deleteByRunId(String runId);

    /**
     * 删除指定任务 ID 的所有消息
     */
    @Query("DELETE FROM chat_messages WHERE task_id = :taskId")
    Mono<Integer> deleteByTaskId(String taskId);

    /**
     * 清理过期消息（保留最近 N 天）
     */
    @Query("DELETE FROM chat_messages WHERE timestamp < :cutoffTime")
    Mono<Integer> deleteOlderThan(Instant cutoffTime);
}
