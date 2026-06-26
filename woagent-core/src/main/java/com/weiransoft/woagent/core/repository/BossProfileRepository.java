package com.weiransoft.woagent.core.repository;

import com.weiransoft.woagent.core.entity.BossProfileEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * BOSS 画像数据访问接口
 */
@Repository
public interface BossProfileRepository extends JpaRepository<BossProfileEntity, String> {

    /**
     * 根据用户ID查找 BOSS 画像
     *
     * @param userId 用户ID
     * @return BOSS 画像
     */
    Optional<BossProfileEntity> findByUserId(String userId);

    /**
     * 根据用户ID查找活跃的 BOSS 画像
     *
     * @param userId 用户ID
     * @param active 是否活跃
     * @return BOSS 画像
     */
    Optional<BossProfileEntity> findByUserIdAndActive(String userId, boolean active);

    /**
     * 查找所有活跃的 BOSS 画像
     *
     * @param active 是否活跃
     * @return BOSS 画像列表
     */
    List<BossProfileEntity> findByActive(boolean active);

    /**
     * 检查用户是否有 BOSS 画像
     *
     * @param userId 用户ID
     * @return 是否存在
     */
    boolean existsByUserId(String userId);

    /**
     * 删除用户的 BOSS 画像
     *
     * @param userId 用户ID
     */
    void deleteByUserId(String userId);
}