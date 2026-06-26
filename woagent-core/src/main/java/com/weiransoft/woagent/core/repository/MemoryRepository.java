package com.weiransoft.woagent.core.repository;

import com.weiransoft.woagent.core.entity.Memory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * 记忆数据访问接口
 */
@Repository
public interface MemoryRepository extends JpaRepository<Memory, String> {

    /**
     * 根据智能体ID查找记忆
     */
    List<Memory> findByAgentId(String agentId);

    /**
     * 根据工作空间ID查找记忆
     */
    List<Memory> findByWorkspaceId(String workspaceId);

    /**
     * 根据记忆类型查找记忆
     */
    List<Memory> findByMemoryType(String memoryType);

    /**
     * 根据智能体ID和类型查找记忆
     */
    List<Memory> findByAgentIdAndMemoryType(String agentId, String memoryType);

    /**
     * 根据会话ID查找记忆
     */
    List<Memory> findByConversationId(String conversationId);

    /**
     * 根据来源查找记忆
     */
    List<Memory> findBySource(String source);

    /**
     * 根据重要性排序查找记忆
     */
    List<Memory> findByAgentIdOrderByImportanceDesc(String agentId);

    /**
     * 根据访问次数排序查找记忆
     */
    List<Memory> findByAgentIdOrderByAccessCountDesc(String agentId);

    /**
     * 根据智能体ID查找除了指定ID之外的记忆
     */
    List<Memory> findByAgentIdAndIdNot(String agentId, String id);

    /**
     * 根据智能体ID删除记忆
     */
    void deleteByAgentId(String agentId);
}
