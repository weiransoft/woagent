package com.weiransoft.woagent.core.repository;

import com.weiransoft.woagent.core.entity.Config;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * 配置数据访问接口
 */
@Repository
public interface ConfigRepository extends JpaRepository<Config, String> {

    /**
     * 根据键查找配置
     */
    Optional<Config> findByKey(String key);

    /**
     * 根据层级查找配置
     */
    List<Config> findByLayer(String layer);

    /**
     * 根据所有者ID查找配置
     */
    List<Config> findByOwnerId(String ownerId);

    /**
     * 根据键和层级查找配置
     */
    Optional<Config> findByKeyAndLayer(String key, String layer);

    /**
     * 根据键和所有者ID查找配置
     */
    Optional<Config> findByKeyAndOwnerId(String key, String ownerId);

    /**
     * 检查键是否存在
     */
    boolean existsByKey(String key);

    /**
     * 根据安全级别查找配置
     */
    List<Config> findBySecurityLevel(String securityLevel);
}
