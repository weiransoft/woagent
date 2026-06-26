package com.weiransoft.woagent.core.repository;

import com.weiransoft.woagent.core.entity.Message;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * 消息数据访问接口
 */
@Repository
public interface MessageRepository extends JpaRepository<Message, String> {

    /**
     * 根据会话ID查找消息
     */
    List<Message> findByConversationId(String conversationId);

    /**
     * 根据会话ID按创建时间排序查找消息
     */
    List<Message> findByConversationIdOrderByCreatedAtAsc(String conversationId);

    /**
     * 根据发送者ID查找消息
     */
    List<Message> findBySenderId(String senderId);

    /**
     * 根据会话ID和发送者类型查找消息
     */
    List<Message> findByConversationIdAndSenderType(String conversationId, String senderType);

    /**
     * 根据父消息ID查找回复消息
     */
    List<Message> findByParentId(String parentId);
}
