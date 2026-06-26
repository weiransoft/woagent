package com.weiransoft.woagent.core.repository;

import com.weiransoft.woagent.core.entity.SessionMessageEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 会话消息数据访问接口
 * 为 ContextManager 提供数据库持久化支持
 * 
 * 主要功能：
 * - 保存会话消息到数据库
 * - 按会话ID查询消息历史
 * - 支持按序号排序的消息列表
 * - 清理过期会话
 */
@Repository
public interface SessionMessageRepository extends JpaRepository<SessionMessageEntity, String> {

    /**
     * 根据会话ID查询所有消息，按序号升序排列
     * 
     * @param sessionId 会话ID
     * @return 消息列表（按序号升序）
     */
    @Query("SELECT m FROM SessionMessageEntity m WHERE m.sessionId = :sessionId ORDER BY m.sequence ASC")
    List<SessionMessageEntity> findBySessionIdOrderBySequence(@Param("sessionId") String sessionId);

    /**
     * 根据会话ID查询最近的N条消息
     * 
     * @param sessionId 会话ID
     * @param limit 限制数量
     * @return 最近的N条消息
     */
    @Query(value = "SELECT m FROM SessionMessageEntity m WHERE m.sessionId = :sessionId ORDER BY m.sequence DESC LIMIT :limit")
    List<SessionMessageEntity> findRecentMessages(@Param("sessionId") String sessionId, @Param("limit") int limit);

    /**
     * 查询会话的最大序号
     * 
     * @param sessionId 会话ID
     * @return 最大序号，如果会话不存在则返回0
     */
    @Query("SELECT COALESCE(MAX(m.sequence), 0) FROM SessionMessageEntity m WHERE m.sessionId = :sessionId")
    int findMaxSequenceBySessionId(@Param("sessionId") String sessionId);

    /**
     * 删除指定会话的所有消息
     * <p>
     * 该操作属于数据修改，必须在事务边界内执行；在 Repository 层声明 {@code @Transactional}
     * 可保证调用方（包括异步线程）始终运行在一个独立事务中，避免 Hibernate 抛出
     * "Executing an update/delete query" 异常。
     *
     * @param sessionId 会话ID
     */
    @Modifying
    @Transactional
    @Query("DELETE FROM SessionMessageEntity m WHERE m.sessionId = :sessionId")
    void deleteBySessionId(@Param("sessionId") String sessionId);

    /**
     * 统计会话消息数量
     * 
     * @param sessionId 会话ID
     * @return 消息数量
     */
    long countBySessionId(@Param("sessionId") String sessionId);

    /**
     * 查询所有有消息的会话ID列表（去重）
     * 
     * @return 会话ID列表
     */
    @Query("SELECT DISTINCT m.sessionId FROM SessionMessageEntity m ORDER BY m.sessionId")
    List<String> findDistinctSessionIds();
}