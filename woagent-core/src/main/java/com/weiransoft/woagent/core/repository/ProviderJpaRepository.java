package com.weiransoft.woagent.core.repository;

import com.weiransoft.woagent.core.entity.ProviderEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * 供应商 Repository
 * 用于访问和操作供应商数据
 */
@Repository
public interface ProviderJpaRepository extends JpaRepository<ProviderEntity, String> {

    /**
     * 根据供应商名称查找供应商
     * @param providerName 供应商名称
     * @return 供应商实体
     */
    Optional<ProviderEntity> findByProviderName(String providerName);

    /**
     * 根据供应商类型查找供应商列表
     * @param providerType 供应商类型
     * @return 供应商列表
     */
    List<ProviderEntity> findByProviderType(String providerType);

    /**
     * 根据启用状态查找供应商列表
     * @param enabled 是否启用
     * @return 供应商列表
     */
    List<ProviderEntity> findByEnabled(Boolean enabled);

    /**
     * 根据健康状态查找供应商列表
     * @param healthy 健康状态
     * @return 供应商列表
     */
    List<ProviderEntity> findByHealthy(Boolean healthy);

    /**
     * 根据启用状态和健康状态查找供应商列表
     * @param enabled 是否启用
     * @param healthy 健康状态
     * @return 供应商列表
     */
    List<ProviderEntity> findByEnabledAndHealthy(Boolean enabled, Boolean healthy);

    /**
     * 根据优先级查找供应商列表（按优先级降序）
     * @return 供应商列表
     */
    List<ProviderEntity> findAllByOrderByPriorityDesc();

    /**
     * 根据启用状态和优先级查找供应商列表（按优先级降序）
     * @param enabled 是否启用
     * @return 供应商列表
     */
    List<ProviderEntity> findByEnabledTrueOrderByPriorityDesc();

    /**
     * 查找需要同步的供应商（最后同步时间早于指定时间）
     * @param syncInterval 同步间隔（分钟）
     * @return 需要同步的供应商列表
     */
    @Query("SELECT p FROM ProviderEntity p WHERE p.enabled = true AND " +
           "(p.lastSyncTime IS NULL OR p.lastSyncTime < :threshold)")
    List<ProviderEntity> findProvidersNeedSync(@Param("threshold") LocalDateTime threshold);

    /**
     * 查找需要健康检查的供应商（最后健康检查时间早于指定时间）
     * @param healthCheckInterval 健康检查间隔（分钟）
     * @return 需要健康检查的供应商列表
     */
    @Query("SELECT p FROM ProviderEntity p WHERE p.enabled = true AND " +
           "(p.lastHealthCheck IS NULL OR p.lastHealthCheck < :threshold)")
    List<ProviderEntity> findProvidersNeedHealthCheck(@Param("threshold") LocalDateTime threshold);

    /**
     * 更新供应商的健康状态
     * @param providerName 供应商名称
     * @param healthy 健康状态
     * @param lastHealthCheck 最后健康检查时间
     * @return 更新的记录数
     */
    @Query("UPDATE ProviderEntity p SET p.healthy = :healthy, p.lastHealthCheck = :lastHealthCheck " +
           "WHERE p.providerName = :providerName")
    int updateHealthStatus(@Param("providerName") String providerName,
                        @Param("healthy") Boolean healthy,
                        @Param("lastHealthCheck") LocalDateTime lastHealthCheck);

    /**
     * 更新供应商的模型数量
     * @param providerName 供应商名称
     * @param modelCount 模型数量
     * @param lastSyncTime 最后同步时间
     * @return 更新的记录数
     */
    @Query("UPDATE ProviderEntity p SET p.modelCount = :modelCount, p.lastSyncTime = :lastSyncTime " +
           "WHERE p.providerName = :providerName")
    int updateModelCount(@Param("providerName") String providerName,
                      @Param("modelCount") Integer modelCount,
                      @Param("lastSyncTime") LocalDateTime lastSyncTime);

    /**
     * 统计启用的供应商数量
     * @return 启用的供应商数量
     */
    long countByEnabledTrue();

    /**
     * 统计健康的供应商数量
     * @return 健康的供应商数量
     */
    long countByHealthyTrue();
}
