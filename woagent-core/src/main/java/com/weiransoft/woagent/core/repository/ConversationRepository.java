package com.weiransoft.woagent.core.repository;

import com.weiransoft.woagent.core.entity.Conversation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * 会话数据访问接口
 */
@Repository
public interface ConversationRepository extends JpaRepository<Conversation, String> {

    /**
     * 根据工作空间ID查找会话
     */
    List<Conversation> findByWorkspaceId(String workspaceId);

    /**
     * 根据用户ID查找会话
     */
    List<Conversation> findByUserId(String userId);

    /**
     * 根据状态查找会话
     */
    List<Conversation> findByStatus(String status);

    /**
     * 根据工作空间ID和状态查找会话
     */
    List<Conversation> findByWorkspaceIdAndStatus(String workspaceId, String status);

    /**
     * 根据用户ID和状态查找会话
     */
    List<Conversation> findByUserIdAndStatus(String userId, String status);

    /**
     * 根据会话类型查找会话
     */
    List<Conversation> findByConversationType(String conversationType);
}
