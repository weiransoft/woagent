package com.weiransoft.woagent.core.repository;

import com.weiransoft.woagent.core.entity.KnowledgeItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * 知识项数据访问接口
 */
@Repository
public interface KnowledgeItemRepository extends JpaRepository<KnowledgeItem, String> {

    /**
     * 根据工作空间ID查找知识项
     */
    List<KnowledgeItem> findByWorkspaceId(String workspaceId);

    /**
     * 根据知识类型查找知识项
     */
    List<KnowledgeItem> findByKnowledgeType(String knowledgeType);

    /**
     * 根据分类查找知识项
     */
    List<KnowledgeItem> findByCategory(String category);

    /**
     * 根据来源查找知识项
     */
    List<KnowledgeItem> findBySource(String source);

    /**
     * 根据来源ID查找知识项
     */
    List<KnowledgeItem> findBySourceId(String sourceId);

    /**
     * 根据工作空间ID和类型查找知识项
     */
    List<KnowledgeItem> findByWorkspaceIdAndKnowledgeType(String workspaceId, String knowledgeType);

    /**
     * 根据工作空间ID和分类查找知识项
     */
    List<KnowledgeItem> findByWorkspaceIdAndCategory(String workspaceId, String category);

    /**
     * 根据创建者查找知识项
     */
    List<KnowledgeItem> findByCreatedBy(String createdBy);

    /**
     * 根据用途查找知识项
     */
    List<KnowledgeItem> findByPurpose(String purpose);

    /**
     * 查找访问次数最多的知识项
     */
    List<KnowledgeItem> findAllByOrderByAccessCountDesc();
}
