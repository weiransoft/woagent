package com.weiransoft.woagent.core.repository;

import com.weiransoft.woagent.core.entity.ChatMessageEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;

/**
 * 聊天消息数据访问接口
 */
@Repository
public interface ChatMessageJpaRepository extends JpaRepository<ChatMessageEntity, String> {

    /**
     * 根据运行 ID 查询消息
     */
    List<ChatMessageEntity> findByRunId(String runId);

    /**
     * 根据运行 ID 按时间排序查询消息
     */
    @Query("SELECT m FROM ChatMessageEntity m WHERE m.runId = :runId ORDER BY m.timestamp ASC")
    List<ChatMessageEntity> findByRunIdOrderByTimestamp(@Param("runId") String runId);

    /**
     * 根据任务 ID 查询消息
     */
    List<ChatMessageEntity> findByTaskId(String taskId);

    /**
     * 根据运行 ID 和任务 ID 查询消息
     */
    @Query("SELECT m FROM ChatMessageEntity m WHERE m.runId = :runId AND m.taskId = :taskId ORDER BY m.timestamp ASC")
    List<ChatMessageEntity> findByRunIdAndTaskId(@Param("runId") String runId, @Param("taskId") String taskId);

    /**
     * 根据消息类型查询消息
     */
    List<ChatMessageEntity> findByMessageType(String messageType);

    /**
     * 根据发送者查询消息
     */
    List<ChatMessageEntity> findBySenderId(String senderId);

    /**
     * 根据会话 ID 查询消息
     */
    @Query("SELECT m FROM ChatMessageEntity m WHERE m.conversationId = :conversationId ORDER BY m.timestamp ASC")
    List<ChatMessageEntity> findByConversationIdOrderByTimestamp(@Param("conversationId") String conversationId);

    /**
     * 查询未读消息
     */
    List<ChatMessageEntity> findByIsReadFalse();

    /**
     * 查询指定接收者的未读消息
     */
    List<ChatMessageEntity> findByRecipientIdAndIsReadFalse(String recipientId);

    /**
     * 根据时间范围查询消息
     */
    List<ChatMessageEntity> findByTimestampBetween(Instant start, Instant end);

    /**
     * 查询最近的消息
     */
    @Query(value = "SELECT m FROM ChatMessageEntity m ORDER BY m.timestamp DESC LIMIT :limit")
    List<ChatMessageEntity> findRecentMessages(@Param("limit") int limit);

    /**
     * 统计未读消息数量
     */
    long countByIsReadFalse();

    /**
     * 统计指定接收者的未读消息数量
     */
    long countByRecipientIdAndIsReadFalse(String recipientId);
}
