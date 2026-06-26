package com.weiransoft.woagent.core.repository;

import com.weiransoft.woagent.core.entity.CostRecordEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 成本记录数据访问接口
 */
@Repository
public interface CostRecordRepository extends JpaRepository<CostRecordEntity, String> {

    /**
     * 根据会话 ID 查询成本记录
     */
    List<CostRecordEntity> findBySessionId(String sessionId);

    /**
     * 根据会话 ID 按时间倒序查询成本记录
     */
    @Query("SELECT r FROM CostRecordEntity r WHERE r.sessionId = :sessionId ORDER BY r.createdAt DESC")
    List<CostRecordEntity> findBySessionIdOrderByCreatedAtDesc(@Param("sessionId") String sessionId);

    /**
     * 根据供应商名称查询成本记录
     */
    List<CostRecordEntity> findByProviderName(String providerName);

    /**
     * 根据供应商名称按时间倒序查询成本记录
     */
    @Query("SELECT r FROM CostRecordEntity r WHERE r.providerName = :providerName ORDER BY r.createdAt DESC")
    List<CostRecordEntity> findByProviderNameOrderByCreatedAtDesc(@Param("providerName") String providerName);

    /**
     * 根据模型名称查询成本记录
     */
    List<CostRecordEntity> findByModelName(String modelName);

    /**
     * 根据模型名称按时间倒序查询成本记录
     */
    @Query("SELECT r FROM CostRecordEntity r WHERE r.modelName = :modelName ORDER BY r.createdAt DESC")
    List<CostRecordEntity> findByModelNameOrderByCreatedAtDesc(@Param("modelName") String modelName);

    /**
     * 根据日期查询成本记录
     */
    @Query("SELECT r FROM CostRecordEntity r WHERE DATE(r.createdAt) = :date ORDER BY r.createdAt DESC")
    List<CostRecordEntity> findByDate(@Param("date") LocalDate date);

    /**
     * 根据日期范围查询成本记录
     */
    @Query("SELECT r FROM CostRecordEntity r WHERE DATE(r.createdAt) BETWEEN :startDate AND :endDate ORDER BY r.createdAt DESC")
    List<CostRecordEntity> findByDateRange(@Param("startDate") LocalDate startDate, @Param("endDate") LocalDate endDate);

    /**
     * 根据时间范围查询成本记录
     */
    List<CostRecordEntity> findByCreatedAtBetween(LocalDateTime start, LocalDateTime end);

    /**
     * 根据供应商和模型查询成本记录
     */
    @Query("SELECT r FROM CostRecordEntity r WHERE r.providerName = :providerName AND r.modelName = :modelName ORDER BY r.createdAt DESC")
    List<CostRecordEntity> findByProviderNameAndModelName(@Param("providerName") String providerName, @Param("modelName") String modelName);

    /**
     * 统计指定会话的成本记录数量
     */
    long countBySessionId(String sessionId);

    /**
     * 统计指定供应商的成本记录数量
     */
    long countByProviderName(String providerName);

    /**
     * 统计指定模型的成本记录数量
     */
    long countByModelName(String modelName);

    /**
     * 统计指定日期的成本记录数量
     */
    @Query("SELECT COUNT(r) FROM CostRecordEntity r WHERE DATE(r.createdAt) = :date")
    long countByDate(@Param("date") LocalDate date);

    /**
     * 计算指定会话的总成本
     */
    @Query("SELECT SUM(r.totalCost) FROM CostRecordEntity r WHERE r.sessionId = :sessionId")
    java.math.BigDecimal sumTotalCostBySessionId(@Param("sessionId") String sessionId);

    /**
     * 计算指定供应商的总成本
     */
    @Query("SELECT SUM(r.totalCost) FROM CostRecordEntity r WHERE r.providerName = :providerName")
    java.math.BigDecimal sumTotalCostByProviderName(@Param("providerName") String providerName);

    /**
     * 计算指定模型的总成本
     */
    @Query("SELECT SUM(r.totalCost) FROM CostRecordEntity r WHERE r.modelName = :modelName")
    java.math.BigDecimal sumTotalCostByModelName(@Param("modelName") String modelName);

    /**
     * 计算指定日期的总成本
     */
    @Query("SELECT SUM(r.totalCost) FROM CostRecordEntity r WHERE DATE(r.createdAt) = :date")
    java.math.BigDecimal sumTotalCostByDate(@Param("date") LocalDate date);

    /**
     * 计算指定日期范围的总成本
     */
    @Query("SELECT SUM(r.totalCost) FROM CostRecordEntity r WHERE DATE(r.createdAt) BETWEEN :startDate AND :endDate")
    java.math.BigDecimal sumTotalCostByDateRange(@Param("startDate") LocalDate startDate, @Param("endDate") LocalDate endDate);

    /**
     * 计算指定会话的总 token 数量
     */
    @Query("SELECT SUM(r.totalTokens) FROM CostRecordEntity r WHERE r.sessionId = :sessionId")
    Integer sumTotalTokensBySessionId(@Param("sessionId") String sessionId);

    /**
     * 计算指定供应商的总 token 数量
     */
    @Query("SELECT SUM(r.totalTokens) FROM CostRecordEntity r WHERE r.providerName = :providerName")
    Integer sumTotalTokensByProviderName(@Param("providerName") String providerName);

    /**
     * 计算指定模型的总 token 数量
     */
    @Query("SELECT SUM(r.totalTokens) FROM CostRecordEntity r WHERE r.modelName = :modelName")
    Integer sumTotalTokensByModelName(@Param("modelName") String modelName);

    /**
     * 删除指定日期之前的记录
     */
    @Query("DELETE FROM CostRecordEntity r WHERE DATE(r.createdAt) < :date")
    int deleteByCreatedAtBefore(@Param("date") LocalDate date);

    /**
     * 查询最近的成本记录
     */
    @Query("SELECT r FROM CostRecordEntity r ORDER BY r.createdAt DESC")
    List<CostRecordEntity> findMostRecent();

    /**
     * 查询指定数量的最近成本记录
     */
    @Query("SELECT r FROM CostRecordEntity r ORDER BY r.createdAt DESC LIMIT :limit")
    List<CostRecordEntity> findMostRecentLimit(@Param("limit") int limit);

    /**
     * 查询成功的成本记录
     */
    List<CostRecordEntity> findBySuccessTrue();

    /**
     * 查询失败的成本记录
     */
    List<CostRecordEntity> findBySuccessFalse();

    /**
     * 查询指定供应商的成功成本记录
     */
    @Query("SELECT r FROM CostRecordEntity r WHERE r.providerName = :providerName AND r.success = true ORDER BY r.createdAt DESC")
    List<CostRecordEntity> findByProviderNameAndSuccessTrue(@Param("providerName") String providerName);
}