package com.weiransoft.woagent.core.cost.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.weiransoft.woagent.core.cost.model.CostRecord;
import com.weiransoft.woagent.core.entity.CostRecordEntity;
import com.weiransoft.woagent.core.repository.CostRecordRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * 成本存储服务
 * 使用 JPA Repository 存储成本记录，支持内存存储模式（用于测试）
 * 
 * 功能特性：
 * - 使用数据库持久化存储成本记录
 * - 支持内存存储模式（用于测试）
 * - 支持按日期、会话、供应商、模型等条件查询
 * - 提供记录的增删改查操作
 * - 完整的错误处理和日志记录
 */
@Component
public class CostStorage {
    
    private static final Logger logger = LoggerFactory.getLogger(CostStorage.class);
    
    private final CostRecordRepository repository;
    private final ObjectMapper objectMapper;
    private final List<CostRecord> memoryStorage;
    
    public CostStorage(CostRecordRepository repository) {
        this.repository = repository;
        this.objectMapper = new ObjectMapper();
        this.memoryStorage = new ArrayList<>();
        logger.info("CostStorage 初始化完成（数据库模式）");
    }
    
    /**
     * 创建仅使用内存存储的 CostStorage（用于测试）
     */
    public CostStorage() {
        this.repository = null;
        this.objectMapper = new ObjectMapper();
        this.memoryStorage = new ArrayList<>();
        logger.info("CostStorage 初始化完成（内存模式）");
    }
    
    /**
     * 添加成本记录
     * 
     * @param record 成本记录
     * @return 是否添加成功
     */
    public boolean addRecord(CostRecord record) {
        if (record == null) {
            logger.warn("尝试添加空的成本记录");
            return false;
        }

        try {
            // 如果 repository 为空，使用内存存储
            if (repository == null) {
                logger.debug("使用内存存储添加成本记录：provider={}, model={}, cost={}", 
                    record.getProviderName(), record.getModelName(), record.getTotalCost());
                record.setId(UUID.randomUUID().toString());
                record.setCreatedAt(LocalDateTime.now());
                record.setUpdatedAt(LocalDateTime.now());
                memoryStorage.add(record);
                logger.info("内存存储添加成功：id={}, provider={}, model={}", 
                    record.getId(), record.getProviderName(), record.getModelName());
                return true;
            }
            
            // 否则使用数据库存储
            logger.debug("添加成本记录：provider={}, model={}, cost={}", 
                record.getProviderName(), record.getModelName(), record.getTotalCost());
            
            CostRecordEntity entity = convertToEntity(record);
            CostRecordEntity saved = repository.save(entity);
            
            if (saved != null) {
                logger.info("成本记录添加成功：id={}, provider={}, model={}", 
                    saved.getId(), record.getProviderName(), record.getModelName());
                return true;
            } else {
                logger.error("成本记录保存失败：保存操作返回 null");
                return false;
            }
        } catch (Exception e) {
            logger.error("添加成本记录失败：provider={}, model={}, error={}", 
                record.getProviderName(), record.getModelName(), e.getMessage(), e);
            return false;
        }
    }
    
    /**
     * 获取所有成本记录
     * 
     * @return 成本记录列表
     */
    public List<CostRecord> getAllRecords() {
        try {
            // 如果 repository 为空，使用内存存储
            if (repository == null) {
                logger.debug("从内存存储获取所有成本记录");
                return new ArrayList<>(memoryStorage);
            }
            
            logger.debug("获取所有成本记录");
            List<CostRecordEntity> entities = repository.findAll();
            List<CostRecord> records = entities.stream()
                .map(this::convertToModel)
                .collect(Collectors.toList());
            
            logger.info("成功获取所有成本记录：count={}", records.size());
            return records;
        } catch (Exception e) {
            logger.error("获取所有成本记录失败：error={}", e.getMessage(), e);
            return new ArrayList<>();
        }
    }
    
    /**
     * 按日期获取成本记录
     * 
     * @param date 日期
     * @return 成本记录列表
     */
    public List<CostRecord> getRecordsByDate(LocalDate date) {
        if (date == null) {
            logger.warn("尝试获取 null 日期的成本记录");
            return new ArrayList<>();
        }

        try {
            // 如果 repository 为空，使用内存存储
            if (repository == null) {
                logger.debug("从内存存储按日期获取成本记录：date={}", date);
                return memoryStorage.stream()
                    .filter(r -> r.getCreatedAt() != null && 
                           r.getCreatedAt().toLocalDate().equals(date))
                    .collect(Collectors.toList());
            }
            
            logger.debug("按日期获取成本记录：date={}", date);
            LocalDateTime start = date.atStartOfDay();
            LocalDateTime end = date.atTime(java.time.LocalTime.MAX);
            List<CostRecordEntity> entities = repository.findByCreatedAtBetween(start, end);
            List<CostRecord> records = entities.stream()
                .map(this::convertToModel)
                .collect(Collectors.toList());
            
            logger.info("成功获取日期 {} 的成本记录：count={}", date, records.size());
            return records;
        } catch (Exception e) {
            logger.error("按日期获取成本记录失败：date={}, error={}", date, e.getMessage(), e);
            return new ArrayList<>();
        }
    }
    
    /**
     * 按日期范围获取成本记录
     * 
     * @param startDate 开始日期
     * @param endDate 结束日期
     * @return 成本记录列表
     */
    public List<CostRecord> getRecordsByDateRange(LocalDate startDate, LocalDate endDate) {
        if (startDate == null || endDate == null) {
            logger.warn("尝试获取 null 日期范围的成本记录：start={}, end={}", startDate, endDate);
            return new ArrayList<>();
        }

        try {
            // 如果 repository 为空，使用内存存储
            if (repository == null) {
                logger.debug("从内存存储按日期范围获取成本记录：start={}, end={}", startDate, endDate);
                return memoryStorage.stream()
                    .filter(r -> r.getCreatedAt() != null && 
                           !r.getCreatedAt().toLocalDate().isBefore(startDate) &&
                           !r.getCreatedAt().toLocalDate().isAfter(endDate))
                    .collect(Collectors.toList());
            }
            
            logger.debug("按日期范围获取成本记录：start={}, end={}", startDate, endDate);
            LocalDateTime start = startDate.atStartOfDay();
            LocalDateTime end = endDate.atTime(java.time.LocalTime.MAX);
            List<CostRecordEntity> entities = repository.findByCreatedAtBetween(start, end);
            List<CostRecord> records = entities.stream()
                .map(this::convertToModel)
                .collect(Collectors.toList());
            
            logger.info("成功获取日期范围 [{}, {}] 的成本记录：count={}", 
                startDate, endDate, records.size());
            return records;
        } catch (Exception e) {
            logger.error("按日期范围获取成本记录失败：start={}, end={}, error={}", 
                startDate, endDate, e.getMessage(), e);
            return new ArrayList<>();
        }
    }
    
    /**
     * 按会话获取成本记录
     * 
     * @param sessionId 会话 ID
     * @return 成本记录列表
     */
    public List<CostRecord> getRecordsBySession(String sessionId) {
        if (sessionId == null || sessionId.isEmpty()) {
            logger.warn("尝试获取 null 或空会话 ID 的成本记录");
            return new ArrayList<>();
        }

        try {
            // 如果 repository 为空，使用内存存储
            if (repository == null) {
                logger.debug("从内存存储按会话获取成本记录：sessionId={}", sessionId);
                return memoryStorage.stream()
                    .filter(r -> sessionId.equals(r.getSessionId()))
                    .collect(Collectors.toList());
            }
            
            logger.debug("按会话获取成本记录：sessionId={}", sessionId);
            List<CostRecordEntity> entities = repository.findBySessionIdOrderByCreatedAtDesc(sessionId);
            List<CostRecord> records = entities.stream()
                .map(this::convertToModel)
                .collect(Collectors.toList());
            
            logger.info("成功获取会话 {} 的成本记录：count={}", sessionId, records.size());
            return records;
        } catch (Exception e) {
            logger.error("按会话获取成本记录失败：sessionId={}, error={}", sessionId, e.getMessage(), e);
            return new ArrayList<>();
        }
    }
    
    /**
     * 按供应商获取成本记录
     * 
     * @param providerName 供应商名称
     * @return 成本记录列表
     */
    public List<CostRecord> getRecordsByProvider(String providerName) {
        if (providerName == null || providerName.isEmpty()) {
            logger.warn("尝试获取 null 或空供应商名称的成本记录");
            return new ArrayList<>();
        }

        try {
            // 如果 repository 为空，使用内存存储
            if (repository == null) {
                logger.debug("从内存存储按供应商获取成本记录：provider={}", providerName);
                return memoryStorage.stream()
                    .filter(r -> providerName.equals(r.getProviderName()))
                    .collect(Collectors.toList());
            }
            
            logger.debug("按供应商获取成本记录：provider={}", providerName);
            List<CostRecordEntity> entities = repository.findByProviderNameOrderByCreatedAtDesc(providerName);
            List<CostRecord> records = entities.stream()
                .map(this::convertToModel)
                .collect(Collectors.toList());
            
            logger.info("成功获取供应商 {} 的成本记录：count={}", providerName, records.size());
            return records;
        } catch (Exception e) {
            logger.error("按供应商获取成本记录失败：provider={}, error={}", providerName, e.getMessage(), e);
            return new ArrayList<>();
        }
    }
    
    /**
     * 按模型获取成本记录
     * 
     * @param modelName 模型名称
     * @return 成本记录列表
     */
    public List<CostRecord> getRecordsByModel(String modelName) {
        if (modelName == null || modelName.isEmpty()) {
            logger.warn("尝试获取 null 或空模型名称的成本记录");
            return new ArrayList<>();
        }

        try {
            // 如果 repository 为空，使用内存存储
            if (repository == null) {
                logger.debug("从内存存储按模型获取成本记录：model={}", modelName);
                return memoryStorage.stream()
                    .filter(r -> modelName.equals(r.getModelName()))
                    .collect(Collectors.toList());
            }
            
            logger.debug("按模型获取成本记录：model={}", modelName);
            List<CostRecordEntity> entities = repository.findByModelNameOrderByCreatedAtDesc(modelName);
            List<CostRecord> records = entities.stream()
                .map(this::convertToModel)
                .collect(Collectors.toList());
            
            logger.info("成功获取模型 {} 的成本记录：count={}", modelName, records.size());
            return records;
        } catch (Exception e) {
            logger.error("按模型获取成本记录失败：model={}, error={}", modelName, e.getMessage(), e);
            return new ArrayList<>();
        }
    }
    
    /**
     * 删除指定日期之前的记录
     * 
     * @param beforeDate 截止日期
     * @return 删除的记录数量
     */
    public int deleteRecordsBefore(LocalDate beforeDate) {
        if (beforeDate == null) {
            logger.warn("尝试删除 null 日期之前的成本记录");
            return 0;
        }

        try {
            // 如果 repository 为空，使用内存存储
            if (repository == null) {
                logger.info("从内存存储删除 {} 之前的成本记录", beforeDate);
                int beforeCount = memoryStorage.size();
                memoryStorage.removeIf(r -> r.getCreatedAt() != null && 
                                            r.getCreatedAt().toLocalDate().isBefore(beforeDate));
                int count = beforeCount - memoryStorage.size();
                logger.info("成功删除 {} 条过期成本记录", count);
                return count;
            }
            
            logger.info("删除 {} 之前的成本记录", beforeDate);
            int count = repository.deleteByCreatedAtBefore(beforeDate);
            logger.info("成功删除 {} 条过期成本记录", count);
            return count;
        } catch (Exception e) {
            logger.error("删除过期成本记录失败：beforeDate={}, error={}", beforeDate, e.getMessage(), e);
            return 0;
        }
    }
    
    /**
     * 获取存储大小（记录数量）
     * 
     * @return 记录数量
     */
    public long getStorageSize() {
        try {
            // 如果 repository 为空，使用内存存储
            if (repository == null) {
                long count = memoryStorage.size();
                logger.debug("当前内存存储成本记录总数：{}", count);
                return count;
            }
            
            long count = repository.count();
            logger.debug("当前成本记录总数：{}", count);
            return count;
        } catch (Exception e) {
            logger.error("获取成本记录总数失败：error={}", e.getMessage(), e);
            return 0;
        }
    }
    
    /**
     * 将 CostRecord 模型转换为 CostRecordEntity 实体
     * 
     * @param model 成本记录模型
     * @return 成本记录实体
     */
    private CostRecordEntity convertToEntity(CostRecord model) {
        if (model == null) {
            logger.warn("尝试转换 null 的 CostRecord 模型");
            return null;
        }
        
        CostRecordEntity entity = new CostRecordEntity();
        
        if (model.getId() == null || model.getId().isEmpty()) {
            entity.setId(UUID.randomUUID().toString());
            logger.debug("为成本记录生成新 ID: {}", entity.getId());
        } else {
            entity.setId(model.getId());
        }
        
        entity.setSessionId(model.getSessionId());
        entity.setProviderName(model.getProviderName());
        entity.setModelName(model.getModelName());
        entity.setBillingMode(model.getBillingMode());
        entity.setInputTokens(model.getInputTokens());
        entity.setOutputTokens(model.getOutputTokens());
        entity.setTotalTokens(model.getTotalTokens());
        entity.setInputTokenPrice(model.getInputTokenPrice());
        entity.setOutputTokenPrice(model.getOutputTokenPrice());
        entity.setInputCost(model.getInputCost());
        entity.setOutputCost(model.getOutputCost());
        entity.setTotalCost(model.getTotalCost());
        entity.setCurrency(model.getCurrency());
        entity.setRequestTime(model.getRequestTime());
        entity.setResponseTime(model.getResponseTime());
        entity.setResponseTimeMs(model.getResponseTimeMs());
        entity.setSuccess(model.getSuccess());
        entity.setErrorMessage(model.getErrorMessage());
        
        if (model.getMetadata() != null) {
            try {
                entity.setMetadata(objectMapper.writeValueAsString(model.getMetadata()));
            } catch (Exception e) {
                logger.error("序列化 metadata 失败：recordId={}, error={}", 
                    entity.getId(), e.getMessage(), e);
            }
        }
        
        entity.setCreatedAt(model.getCreatedAt());
        entity.setUpdatedAt(model.getUpdatedAt());
        
        return entity;
    }
    
    /**
     * 将 CostRecordEntity 实体转换为 CostRecord 模型
     * 
     * @param entity 成本记录实体
     * @return 成本记录模型
     */
    private CostRecord convertToModel(CostRecordEntity entity) {
        if (entity == null) {
            logger.warn("尝试转换 null 的 CostRecordEntity 实体");
            return null;
        }
        
        CostRecord model = new CostRecord();
        model.setId(entity.getId());
        model.setSessionId(entity.getSessionId());
        model.setProviderName(entity.getProviderName());
        model.setModelName(entity.getModelName());
        model.setBillingMode(entity.getBillingMode());
        model.setInputTokens(entity.getInputTokens());
        model.setOutputTokens(entity.getOutputTokens());
        model.setTotalTokens(entity.getTotalTokens());
        model.setInputTokenPrice(entity.getInputTokenPrice());
        model.setOutputTokenPrice(entity.getOutputTokenPrice());
        model.setInputCost(entity.getInputCost());
        model.setOutputCost(entity.getOutputCost());
        model.setTotalCost(entity.getTotalCost());
        model.setCurrency(entity.getCurrency());
        model.setRequestTime(entity.getRequestTime());
        model.setResponseTime(entity.getResponseTime());
        model.setResponseTimeMs(entity.getResponseTimeMs());
        model.setSuccess(entity.getSuccess());
        model.setErrorMessage(entity.getErrorMessage());
        
        if (entity.getMetadata() != null) {
            try {
                model.setMetadata(objectMapper.readValue(entity.getMetadata(), java.util.Map.class));
            } catch (Exception e) {
                logger.error("反序列化 metadata 失败：recordId={}, error={}", 
                    entity.getId(), e.getMessage(), e);
            }
        }
        
        model.setCreatedAt(entity.getCreatedAt());
        model.setUpdatedAt(entity.getUpdatedAt());
        
        return model;
    }
}
