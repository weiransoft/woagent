package com.weiransoft.woagent.core.repository;

import com.weiransoft.woagent.core.entity.MemoryTag;
import com.weiransoft.woagent.core.entity.Tag;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * 标签数据访问接口
 */
@Repository
public interface TagRepository extends JpaRepository<Tag, String> {

    /**
     * 根据名称查找标签
     */
    Optional<Tag> findByName(String name);

    /**
     * 根据名称和维度查找标签
     */
    Optional<Tag> findByNameAndDimension(String name, String dimension);

    /**
     * 根据维度查找标签列表
     */
    List<Tag> findByDimension(String dimension);

    /**
     * 根据名称模糊查询
     */
    List<Tag> findByNameContaining(String name);

    /**
     * 检查标签是否存在
     */
    boolean existsByNameAndDimension(String name, String dimension);

    /**
     * 根据使用次数排序
     */
    List<Tag> findByDimensionOrderByUsageCountDesc(String dimension);

    /**
     * 查找未使用的标签
     */
    List<Tag> findByUsageCount(Integer usageCount);
}
