package com.weiransoft.woagent.core.repository;

import com.weiransoft.woagent.core.entity.ModelEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * 模型 Repository
 * 用于访问和操作模型数据
 */
@Repository
public interface ModelJpaRepository extends JpaRepository<ModelEntity, String> {

    /**
     * 根据供应商名称查找模型列表
     * @param providerName 供应商名称
     * @return 模型列表
     */
    List<ModelEntity> findByProviderName(String providerName);

    /**
     * 根据供应商名称和模型名称查找模型
     * @param providerName 供应商名称
     * @param modelName 模型名称
     * @return 模型实体
     */
    Optional<ModelEntity> findByProviderNameAndModelName(String providerName, String modelName);

    /**
     * 根据模型分类查找模型列表
     * @param category 模型分类
     * @return 模型列表
     */
    List<ModelEntity> findByCategory(String category);

    /**
     * 根据供应商名称和模型分类查找模型列表
     * @param providerName 供应商名称
     * @param category 模型分类
     * @return 模型列表
     */
    List<ModelEntity> findByProviderNameAndCategory(String providerName, String category);

    /**
     * 根据启用状态查找模型列表
     * @param enabled 是否启用
     * @return 模型列表
     */
    List<ModelEntity> findByEnabled(Boolean enabled);

    /**
     * 根据供应商名称和启用状态查找模型列表
     * @param providerName 供应商名称
     * @param enabled 是否启用
     * @return 模型列表
     */
    List<ModelEntity> findByProviderNameAndEnabled(String providerName, Boolean enabled);

    /**
     * 根据默认模型状态查找模型列表
     * @param isDefault 是否为默认模型
     * @return 模型列表
     */
    List<ModelEntity> findByIsDefault(Boolean isDefault);

    /**
     * 根据供应商名称和默认模型状态查找模型
     * @param providerName 供应商名称
     * @param isDefault 是否为默认模型
     * @return 模型实体
     */
    Optional<ModelEntity> findByProviderNameAndIsDefaultTrue(String providerName);

    /**
     * 根据流式输出支持查找模型列表
     * @param supportsStreaming 是否支持流式输出
     * @return 模型列表
     */
    List<ModelEntity> findBySupportsStreaming(Boolean supportsStreaming);

    /**
     * 根据最小上下文长度查找模型列表
     * @param minContextLength 最小上下文长度
     * @return 模型列表
     */
    @Query("SELECT m FROM ModelEntity m WHERE m.maxContextLength >= :minContextLength")
    List<ModelEntity> findByMaxContextLengthGreaterThanEqual(@Param("minContextLength") Integer minContextLength);

    /**
     * 根据多个条件查找模型列表
     * @param providerName 供应商名称
     * @param category 模型分类
     * @param enabled 是否启用
     * @param supportsStreaming 是否支持流式输出
     * @param minContextLength 最小上下文长度
     * @return 模型列表
     */
    @Query("SELECT m FROM ModelEntity m WHERE " +
           "(:providerName IS NULL OR m.providerName = :providerName) AND " +
           "(:category IS NULL OR m.category = :category) AND " +
           "(:enabled IS NULL OR m.enabled = :enabled) AND " +
           "(:supportsStreaming IS NULL OR m.supportsStreaming = :supportsStreaming) AND " +
           "(:minContextLength IS NULL OR m.maxContextLength >= :minContextLength)")
    List<ModelEntity> findByMultipleConditions(
            @Param("providerName") String providerName,
            @Param("category") String category,
            @Param("enabled") Boolean enabled,
            @Param("supportsStreaming") Boolean supportsStreaming,
            @Param("minContextLength") Integer minContextLength);

    /**
     * 根据多个条件查找模型列表并排序（默认模型优先，上下文长度降序）
     * @param providerName 供应商名称
     * @param category 模型分类
     * @param enabled 是否启用
     * @param supportsStreaming 是否支持流式输出
     * @param minContextLength 最小上下文长度
     * @return 模型列表
     */
    @Query("SELECT m FROM ModelEntity m WHERE " +
           "(:providerName IS NULL OR m.providerName = :providerName) AND " +
           "(:category IS NULL OR m.category = :category) AND " +
           "(:enabled IS NULL OR m.enabled = :enabled) AND " +
           "(:supportsStreaming IS NULL OR m.supportsStreaming = :supportsStreaming) AND " +
           "(:minContextLength IS NULL OR m.maxContextLength >= :minContextLength) " +
           "ORDER BY m.isDefault DESC, m.maxContextLength DESC")
    List<ModelEntity> findByMultipleConditionsOrderByPriority(
            @Param("providerName") String providerName,
            @Param("category") String category,
            @Param("enabled") Boolean enabled,
            @Param("supportsStreaming") Boolean supportsStreaming,
            @Param("minContextLength") Integer minContextLength);

    /**
     * 删除指定供应商的所有模型
     * @param providerName 供应商名称
     */
    void deleteByProviderName(String providerName);

    /**
     * 查询需要同步的模型（最后同步时间早于指定时间）
     * @param providerName 供应商名称
     * @param threshold 时间阈值
     * @return 需要同步的模型列表
     */
    @Query("SELECT m FROM ModelEntity m WHERE m.providerName = :providerName AND " +
           "(m.lastSyncTime IS NULL OR m.lastSyncTime < :threshold)")
    List<ModelEntity> findModelsNeedSync(@Param("providerName") String providerName,
                                       @Param("threshold") LocalDateTime threshold);

    /**
     * 统计指定供应商的模型数量
     * @param providerName 供应商名称
     * @return 模型数量
     */
    long countByProviderName(String providerName);

    /**
     * 统计启用的模型数量
     * @param providerName 供应商名称
     * @return 启用的模型数量
     */
    long countByProviderNameAndEnabled(String providerName, Boolean enabled);

    /**
     * 统计指定分类的模型数量
     * @param category 模型分类
     * @return 模型数量
     */
    long countByCategory(String category);

    /**
     * 批量更新模型的同步时间
     * @param providerName 供应商名称
     * @param lastSyncTime 最后同步时间
     * @return 更新的记录数
     */
    @Query("UPDATE ModelEntity m SET m.lastSyncTime = :lastSyncTime " +
           "WHERE m.providerName = :providerName")
    int updateSyncTimeByProviderName(@Param("providerName") String providerName,
                                   @Param("lastSyncTime") LocalDateTime lastSyncTime);

    /**
     * 批量更新模型的启用状态
     * @param providerName 供应商名称
     * @param enabled 是否启用
     * @return 更新的记录数
     */
    @Query("UPDATE ModelEntity m SET m.enabled = :enabled " +
           "WHERE m.providerName = :providerName")
    int updateEnabledByProviderName(@Param("providerName") String providerName,
                                 @Param("enabled") Boolean enabled);
}
