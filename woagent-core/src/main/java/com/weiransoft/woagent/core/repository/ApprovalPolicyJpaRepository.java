package com.weiransoft.woagent.core.repository;

import com.weiransoft.woagent.core.entity.ApprovalPolicyEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

/**
 * 审批策略JPA Repository接口
 * 继承Spring Data JPA的JpaRepository，提供基础的CRUD操作
 */
@Repository
public interface ApprovalPolicyJpaRepository extends JpaRepository<ApprovalPolicyEntity, Long> {

    /**
     * 根据分类查询审批策略
     * @param category 分类
     * @return 审批策略
     */
    Optional<ApprovalPolicyEntity> findByCategory(String category);
}
