package com.weiransoft.woagent.core.repository;

import com.weiransoft.woagent.core.entity.MemoryTag;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 记忆标签关联数据访问接口
 */
@Repository
public interface MemoryTagRepository extends JpaRepository<MemoryTag, String> {

    /**
     * 根据记忆 ID 查找所有标签关联
     */
    List<MemoryTag> findByMemoryId(String memoryId);

    /**
     * 根据标签 ID 查找所有记忆关联
     */
    List<MemoryTag> findByTagId(String tagId);

    /**
     * 根据记忆 ID 和标签 ID 查找关联
     */
    MemoryTag findByMemoryIdAndTagId(String memoryId, String tagId);

    /**
     * 检查记忆和标签是否已关联
     */
    boolean existsByMemoryIdAndTagId(String memoryId, String tagId);

    /**
     * 根据记忆 ID 删除所有关联
     */
    @Transactional
    void deleteByMemoryId(String memoryId);

    /**
     * 根据标签 ID 删除所有关联
     */
    @Transactional
    void deleteByTagId(String tagId);

    /**
     * 根据记忆 ID 列表查找关联
     */
    List<MemoryTag> findByMemoryIdIn(List<String> memoryIds);

    /**
     * 根据标签 ID 列表查找关联
     */
    List<MemoryTag> findByTagIdIn(List<String> tagIds);

    /**
     * 查找具有指定标签的记忆 ID 列表
     */
    @Query("SELECT mt.memoryId FROM MemoryTag mt WHERE mt.tagId = :tagId")
    List<String> findMemoryIdsByTagId(@Param("tagId") String tagId);

    /**
     * 查找具有多个标签的记忆 ID 列表（交集）
     */
    @Query("SELECT mt.memoryId FROM MemoryTag mt WHERE mt.tagId IN :tagIds GROUP BY mt.memoryId HAVING COUNT(DISTINCT mt.tagId) = :tagCount")
    List<String> findMemoryIdsByTagIds(@Param("tagIds") List<String> tagIds, @Param("tagCount") long tagCount);

    /**
     * 根据维度查找标签关联的记忆 ID
     */
    @Query("SELECT mt.memoryId FROM MemoryTag mt JOIN Tag t ON mt.tagId = t.id WHERE t.dimension = :dimension AND t.name = :tagName")
    List<String> findMemoryIdsByDimensionAndTagName(@Param("dimension") String dimension, @Param("tagName") String tagName);

    /**
     * 统计标签使用次数
     */
    @Query("SELECT COUNT(mt) FROM MemoryTag mt WHERE mt.tagId = :tagId")
    long countByTagId(@Param("tagId") String tagId);
}
