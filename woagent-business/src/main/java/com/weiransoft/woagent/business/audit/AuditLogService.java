package com.weiransoft.woagent.business.audit;

import com.weiransoft.woagent.core.entity.AuditLogEntity;
import com.weiransoft.woagent.core.repository.AuditLogJpaRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

/**
 * 审计日志服务类
 * 负责审计日志的创建、查询、统计和导出
 * 
 * 功能特性：
 * - 异步记录审计日志，不阻塞主业务流程
 * - 支持多种查询条件和分页查询
 * - 提供统计分析和报表生成
 * - 支持日志导出（CSV、JSON 格式）
 * - 自动清理过期日志
 */
@Service
public class AuditLogService {

    private static final Logger logger = LoggerFactory.getLogger(AuditLogService.class);

    @Autowired
    private AuditLogJpaRepository auditLogRepository;

    /**
     * 异步记录审计日志
     * 
     * @param log 审计日志实体
     * @return CompletableFuture<AuditLogEntity> 保存后的日志实体
     */
    @Async
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public CompletableFuture<AuditLogEntity> logAsync(AuditLogEntity log) {
        try {
            AuditLogEntity savedLog = auditLogRepository.save(log);
            logger.debug("审计日志已记录：userId={}, action={}, resource={}", 
                log.getUserId(), log.getAction(), log.getResource());
            return CompletableFuture.completedFuture(savedLog);
        } catch (Exception e) {
            logger.warn("审计日志异步保存失败: {}", e.getMessage());
            return CompletableFuture.failedFuture(e);
        }
    }

    /**
     * 同步记录审计日志
     * 
     * @param log 审计日志实体
     * @return 保存后的日志实体
     */
    @Transactional
    public AuditLogEntity log(AuditLogEntity log) {
        try {
            AuditLogEntity savedLog = auditLogRepository.save(log);
            logger.debug("审计日志已记录：userId={}, action={}, resource={}", 
                log.getUserId(), log.getAction(), log.getResource());
            return savedLog;
        } catch (Exception e) {
            logger.error("记录审计日志失败：{}", e.getMessage(), e);
            throw e;
        }
    }

    /**
     * 记录用户操作日志
     * 
     * @param userId 用户 ID
     * @param action 操作类型
     * @param resource 资源路径
     * @param workspaceId 工作空间 ID
     * @param details 详细信息（JSON）
     * @return 保存后的日志实体
     */
    @Transactional
    public AuditLogEntity logUserOperation(String userId, String action, String resource, 
                                           String workspaceId, String details) {
        AuditLogEntity log = AuditLogEntity.userOperation(userId, action, resource, workspaceId);
        log.setDetails(details);
        return log(log);
    }

    /**
     * 记录系统事件日志
     * 
     * @param action 操作类型
     * @param resource 资源路径
     * @param sourceSystem 来源系统
     * @param details 详细信息（JSON）
     * @return 保存后的日志实体
     */
    @Transactional
    public AuditLogEntity logSystemEvent(String action, String resource, 
                                         String sourceSystem, String details) {
        AuditLogEntity log = AuditLogEntity.systemEvent(action, resource, sourceSystem);
        log.setDetails(details);
        return log(log);
    }

    /**
     * 记录业务操作日志
     * 
     * @param userId 用户 ID
     * @param action 操作类型
     * @param objectType 对象类型
     * @param objectId 对象 ID
     * @param workspaceId 工作空间 ID
     * @param beforeData 操作前数据（JSON）
     * @param afterData 操作后数据（JSON）
     * @return 保存后的日志实体
     */
    @Transactional
    public AuditLogEntity logBusinessOperation(String userId, String action, String objectType,
                                               String objectId, String workspaceId,
                                               String beforeData, String afterData) {
        AuditLogEntity log = AuditLogEntity.businessOperation(userId, action, objectType, objectId, workspaceId);
        log.setBeforeData(beforeData);
        log.setAfterData(afterData);
        return log(log);
    }

    /**
     * 记录错误事件日志
     * 
     * @param userId 用户 ID
     * @param action 操作类型
     * @param resource 资源路径
     * @param errorMessage 错误信息
     * @param durationMs 耗时（毫秒）
     * @return 保存后的日志实体
     */
    @Transactional
    public AuditLogEntity logErrorEvent(String userId, String action, String resource,
                                        String errorMessage, Long durationMs) {
        AuditLogEntity log = AuditLogEntity.errorEvent(userId, action, resource, errorMessage);
        log.setDurationMs(durationMs);
        return log(log);
    }

    /**
     * 记录 LLM 调用日志
     * 
     * @param userId 用户 ID
     * @param model 模型名称
     * @param promptTokens 输入 token 数
     * @param completionTokens 输出 token 数
     * @param cost 成本
     * @param durationMs 耗时（毫秒）
     * @param workspaceId 工作空间 ID
     * @return 保存后的日志实体
     */
    @Transactional
    public AuditLogEntity logLLMCall(String userId, String model, int promptTokens,
                                     int completionTokens, double cost, Long durationMs,
                                     String workspaceId) {
        AuditLogEntity log = AuditLogEntity.userOperation(userId, "LLM_CALL", "/api/llm/" + model, workspaceId);
        log.setObjectType("LLM");
        log.setDurationMs(durationMs);
        log.setStatusCode("SUCCESS");
        
        // 构建详细信息
        String details = String.format(
            "{\"model\":\"%s\",\"promptTokens\":%d,\"completionTokens\":%d,\"cost\":%.4f,\"durationMs\":%d}",
            model, promptTokens, completionTokens, cost, durationMs
        );
        log.setDetails(details);
        
        return log(log);
    }

    /**
     * 记录任务创建日志
     * 
     * @param userId 用户 ID
     * @param taskId 任务 ID
     * @param taskType 任务类型
     * @param workspaceId 工作空间 ID
     * @return 保存后的日志实体
     */
    @Transactional
    public AuditLogEntity logTaskCreate(String userId, String taskId, String taskType, String workspaceId) {
        return logBusinessOperation(userId, "CREATE", "TASK", taskId, workspaceId, null, 
                                   String.format("{\"taskType\":\"%s\"}", taskType));
    }

    /**
     * 记录任务更新日志
     * 
     * @param userId 用户 ID
     * @param taskId 任务 ID
     * @param beforeData 更新前数据
     * @param afterData 更新后数据
     * @param workspaceId 工作空间 ID
     * @return 保存后的日志实体
     */
    @Transactional
    public AuditLogEntity logTaskUpdate(String userId, String taskId, String beforeData,
                                        String afterData, String workspaceId) {
        return logBusinessOperation(userId, "UPDATE", "TASK", taskId, workspaceId, beforeData, afterData);
    }

    /**
     * 记录任务删除日志
     * 
     * @param userId 用户 ID
     * @param taskId 任务 ID
     * @param workspaceId 工作空间 ID
     * @return 保存后的日志实体
     */
    @Transactional
    public AuditLogEntity logTaskDelete(String userId, String taskId, String workspaceId) {
        return logBusinessOperation(userId, "DELETE", "TASK", taskId, workspaceId, null, null);
    }

    /**
     * 记录团队对话日志
     * 
     * @param userId 用户 ID
     * @param swarmId 团队 ID
     * @param conversationId 对话 ID
     * @param messageCount 消息数量
     * @param workspaceId 工作空间 ID
     * @return 保存后的日志实体
     */
    @Transactional
    public AuditLogEntity logSwarmConversation(String userId, String swarmId, String conversationId,
                                               int messageCount, String workspaceId) {
        AuditLogEntity log = AuditLogEntity.businessOperation(userId, "CONVERSATION", "SWARM", swarmId, workspaceId);
        log.setObjectId(conversationId);
        log.setDetails(String.format("{\"messageCount\":%d}", messageCount));
        return log(log);
    }

    /**
     * 根据 ID 查询审计日志
     * 
     * @param logId 日志 ID
     * @return 审计日志实体（Optional）
     */
    @Transactional(readOnly = true)
    public Optional<AuditLogEntity> getById(String logId) {
        return auditLogRepository.findById(logId);
    }

    /**
     * 根据用户 ID 查询审计日志（分页）
     * 
     * @param userId 用户 ID
     * @param page 页码
     * @param size 每页大小
     * @return 分页结果
     */
    @Transactional(readOnly = true)
    public Page<AuditLogEntity> getByUserId(String userId, int page, int size) {
        List<AuditLogEntity> allLogs = auditLogRepository.findByUserId(userId);
        // 在内存中进行分页
        int start = page * size;
        if (start >= allLogs.size()) {
            return new org.springframework.data.domain.PageImpl<>(Collections.emptyList(), PageRequest.of(page, size), allLogs.size());
        }
        List<AuditLogEntity> pageContent = allLogs.stream()
            .sorted((a, b) -> b.getTimestamp().compareTo(a.getTimestamp()))
            .skip(start)
            .limit(size)
            .toList();
        return new org.springframework.data.domain.PageImpl<>(pageContent, PageRequest.of(page, size), allLogs.size());
    }

    /**
     * 根据时间范围查询审计日志（分页）
     * 
     * @param start 开始时间
     * @param end 结束时间
     * @param page 页码
     * @param size 每页大小
     * @return 分页结果
     */
    @Transactional(readOnly = true)
    public Page<AuditLogEntity> getByTimeRange(Instant start, Instant end, int page, int size) {
        List<AuditLogEntity> allLogs = auditLogRepository.findByTimestampBetweenOrderByTimestampDesc(start, end);
        // 在内存中进行分页
        int startIdx = page * size;
        if (startIdx >= allLogs.size()) {
            return new org.springframework.data.domain.PageImpl<>(Collections.emptyList(), PageRequest.of(page, size), allLogs.size());
        }
        int endIdx = Math.min(startIdx + size, allLogs.size());
        List<AuditLogEntity> pageContent = allLogs.subList(startIdx, endIdx);
        return new org.springframework.data.domain.PageImpl<>(pageContent, PageRequest.of(page, size), allLogs.size());
    }

    /**
     * 根据条件搜索审计日志
     * 
     * @param userId 用户 ID（可选）
     * @param action 操作类型（可选）
     * @param eventType 事件类型（可选）
     * @param objectType 对象类型（可选）
     * @param granted 是否授权（可选）
     * @param start 开始时间（可选）
     * @param end 结束时间（可选）
     * @param page 页码
     * @param size 每页大小
     * @return 分页结果
     */
    @Transactional(readOnly = true)
    public Page<AuditLogEntity> searchLogs(String userId, String action, String eventType,
                                           String objectType, Boolean granted,
                                           Instant start, Instant end, int page, int size) {
        // 使用自定义查询
        List<AuditLogEntity> logs = auditLogRepository.searchLogs(userId, action, granted, start, end);
        
        // 在内存中过滤 eventType 和 objectType
        if (eventType != null || objectType != null) {
            logs = logs.stream()
                .filter(log -> eventType == null || eventType.equals(log.getEventType()))
                .filter(log -> objectType == null || objectType.equals(log.getObjectType()))
                .toList();
        }
        
        // 在内存中进行分页
        int startIdx = page * size;
        if (startIdx >= logs.size()) {
            return new org.springframework.data.domain.PageImpl<>(Collections.emptyList(), PageRequest.of(page, size), logs.size());
        }
        int endIdx = Math.min(startIdx + size, logs.size());
        List<AuditLogEntity> pageContent = logs.subList(startIdx, endIdx);
        return new org.springframework.data.domain.PageImpl<>(pageContent, PageRequest.of(page, size), logs.size());
    }

    /**
     * 查询高风险日志
     * 
     * @return 高风险日志列表
     */
    @Transactional(readOnly = true)
    public List<AuditLogEntity> getHighRiskLogs() {
        return auditLogRepository.findHighRiskLogs();
    }

    /**
     * 查询授权失败的日志
     * 
     * @return 授权失败日志列表
     */
    @Transactional(readOnly = true)
    public List<AuditLogEntity> getDeniedLogs() {
        return auditLogRepository.findDeniedLogs();
    }

    /**
     * 查询最近的审计日志
     * 
     * @param limit 限制数量
     * @return 日志列表
     */
    @Transactional(readOnly = true)
    public List<AuditLogEntity> getRecentLogs(int limit) {
        return auditLogRepository.findRecentLogs(limit);
    }

    /**
     * 统计用户操作日志数量
     * 
     * @param userId 用户 ID
     * @return 数量
     */
    @Transactional(readOnly = true)
    public long countByUserId(String userId) {
        return auditLogRepository.countByUserId(userId);
    }

    /**
     * 统计指定时间范围内的日志数量
     * 
     * @param start 开始时间
     * @param end 结束时间
     * @return 数量
     */
    @Transactional(readOnly = true)
    public long countByTimeRange(Instant start, Instant end) {
        return auditLogRepository.countByTimestampBetween(start, end);
    }

    /**
     * 统计授权失败的日志数量
     * 
     * @return 数量
     */
    @Transactional(readOnly = true)
    public long countDeniedLogs() {
        return auditLogRepository.countDeniedLogs();
    }

    /**
     * 按操作类型统计日志数量
     * 
     * @param action 操作类型
     * @return 数量
     */
    @Transactional(readOnly = true)
    public long countByAction(String action) {
        return auditLogRepository.countByAction(action);
    }

    /**
     * 按事件类型统计日志数量
     * 
     * @param eventType 事件类型
     * @return 数量
     */
    @Transactional(readOnly = true)
    public long countByEventType(String eventType) {
        return auditLogRepository.findAll().stream()
            .filter(log -> eventType.equals(log.getEventType()))
            .count();
    }

    /**
     * 标记日志为已读
     * 
     * @param logId 日志 ID
     */
    @Transactional
    public void markAsRead(String logId) {
        auditLogRepository.findById(logId).ifPresent(log -> {
            log.markAsRead();
            auditLogRepository.save(log);
        });
    }

    /**
     * 批量标记日志为已读
     * 
     * @param logIds 日志 ID 列表
     */
    @Transactional
    public void markMultipleAsRead(List<String> logIds) {
        List<AuditLogEntity> logs = auditLogRepository.findAllById(logIds);
        logs.forEach(AuditLogEntity::markAsRead);
        auditLogRepository.saveAll(logs);
    }

    /**
     * 删除指定时间之前的审计日志
     * 
     * @param beforeTime 时间戳
     * @return 删除的数量
     */
    @Transactional
    public long deleteBefore(Instant beforeTime) {
        List<AuditLogEntity> logsToDelete = auditLogRepository.findByTimestampBetween(
            Instant.EPOCH, beforeTime
        );
        long count = logsToDelete.size();
        auditLogRepository.deleteAll(logsToDelete);
        logger.info("已清理 {} 条 {} 之前的审计日志", count, beforeTime);
        return count;
    }

    /**
     * 删除指定类型的审计日志
     * 
     * @param eventType 事件类型
     * @param beforeTime 时间戳
     * @return 删除的数量
     */
    @Transactional
    public long deleteByEventType(String eventType, Instant beforeTime) {
        List<AuditLogEntity> allLogs = auditLogRepository.findByTimestampBetween(
            Instant.EPOCH, beforeTime
        );
        
        List<AuditLogEntity> logsToDelete = allLogs.stream()
            .filter(log -> eventType.equals(log.getEventType()))
            .toList();
        
        long count = logsToDelete.size();
        auditLogRepository.deleteAll(logsToDelete);
        logger.info("已清理 {} 条类型为 {} 的审计日志", count, eventType);
        return count;
    }

    /**
     * 导出审计日志为 CSV 格式
     * 
     * @param start 开始时间
     * @param end 结束时间
     * @return CSV 格式的字符串
     */
    @Transactional(readOnly = true)
    public String exportToCsv(Instant start, Instant end) {
        List<AuditLogEntity> logs = auditLogRepository.findByTimestampBetweenOrderByTimestampDesc(start, end);
        
        StringBuilder csv = new StringBuilder();
        // 添加表头
        csv.append("日志 ID,用户 ID,操作类型，资源，事件类型，对象类型，时间戳，IP 地址，风险等级，状态码\n");
        
        // 添加数据行
        for (AuditLogEntity log : logs) {
            csv.append(escapeCsv(log.getLogId())).append(",")
               .append(escapeCsv(log.getUserId())).append(",")
               .append(escapeCsv(log.getAction())).append(",")
               .append(escapeCsv(log.getResource())).append(",")
               .append(escapeCsv(log.getEventType())).append(",")
               .append(escapeCsv(log.getObjectType())).append(",")
               .append(log.getTimestamp()).append(",")
               .append(escapeCsv(log.getIpAddress())).append(",")
               .append(escapeCsv(log.getRiskLevel())).append(",")
               .append(escapeCsv(log.getStatusCode())).append("\n");
        }
        
        return csv.toString();
    }

    /**
     * 导出审计日志为 JSON 格式
     * 
     * @param start 开始时间
     * @param end 结束时间
     * @return JSON 格式的字符串
     */
    @Transactional(readOnly = true)
    public String exportToJson(Instant start, Instant end) {
        List<AuditLogEntity> logs = auditLogRepository.findByTimestampBetweenOrderByTimestampDesc(start, end);
        
        StringBuilder json = new StringBuilder("[\n");
        for (int i = 0; i < logs.size(); i++) {
            AuditLogEntity log = logs.get(i);
            json.append("  {\n");
            json.append("    \"logId\": \"").append(log.getLogId()).append("\",\n");
            json.append("    \"userId\": \"").append(log.getUserId()).append("\",\n");
            json.append("    \"action\": \"").append(log.getAction()).append("\",\n");
            json.append("    \"resource\": \"").append(log.getResource()).append("\",\n");
            json.append("    \"eventType\": \"").append(log.getEventType()).append("\",\n");
            json.append("    \"objectType\": \"").append(log.getObjectType()).append("\",\n");
            json.append("    \"timestamp\": \"").append(log.getTimestamp()).append("\",\n");
            json.append("    \"granted\": ").append(log.isGranted()).append(",\n");
            json.append("    \"riskLevel\": \"").append(log.getRiskLevel() != null ? log.getRiskLevel() : "").append("\",\n");
            json.append("    \"statusCode\": \"").append(log.getStatusCode() != null ? log.getStatusCode() : "").append("\"\n");
            json.append("  }");
            if (i < logs.size() - 1) {
                json.append(",");
            }
            json.append("\n");
        }
        json.append("]");
        
        return json.toString();
    }

    /**
     * CSV 转义方法
     * 
     * @param value 原始值
     * @return 转义后的值
     */
    private String escapeCsv(String value) {
        if (value == null) {
            return "";
        }
        // 如果包含逗号、引号或换行符，需要用引号包裹
        if (value.contains(",") || value.contains("\"") || value.contains("\n")) {
            return "\"" + value.replace("\"", "\"\"") + "\"";
        }
        return value;
    }

    /**
     * 获取审计日志统计信息
     * 
     * @param start 开始时间
     * @param end 结束时间
     * @return 统计信息 Map
     */
    @Transactional(readOnly = true)
    public Map<String, Object> getStatistics(Instant start, Instant end) {
        List<AuditLogEntity> logs = auditLogRepository.findByTimestampBetween(start, end);
        
        long totalCount = logs.size();
        long userOperationCount = logs.stream().filter(l -> "USER_OPERATION".equals(l.getEventType())).count();
        long systemEventCount = logs.stream().filter(l -> "SYSTEM_EVENT".equals(l.getEventType())).count();
        long businessOperationCount = logs.stream().filter(l -> "BUSINESS_OPERATION".equals(l.getEventType())).count();
        long deniedCount = logs.stream().filter(l -> !l.isGranted()).count();
        long highRiskCount = logs.stream().filter(l -> "HIGH".equals(l.getRiskLevel()) || "CRITICAL".equals(l.getRiskLevel())).count();
        
        // 按操作类型分组统计
        Map<String, Long> actionStats = logs.stream()
            .collect(java.util.stream.Collectors.groupingBy(
                AuditLogEntity::getAction,
                java.util.stream.Collectors.counting()
            ));
        
        // 按对象类型分组统计
        Map<String, Long> objectTypeStats = logs.stream()
            .filter(l -> l.getObjectType() != null)
            .collect(java.util.stream.Collectors.groupingBy(
                AuditLogEntity::getObjectType,
                java.util.stream.Collectors.counting()
            ));
        
        return Map.of(
            "totalCount", totalCount,
            "userOperationCount", userOperationCount,
            "systemEventCount", systemEventCount,
            "businessOperationCount", businessOperationCount,
            "deniedCount", deniedCount,
            "highRiskCount", highRiskCount,
            "actionStats", actionStats,
            "objectTypeStats", objectTypeStats,
            "startTime", start.toString(),
            "endTime", end.toString()
        );
    }
}
