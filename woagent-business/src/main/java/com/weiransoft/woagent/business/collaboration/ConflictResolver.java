package com.weiransoft.woagent.business.collaboration;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.weiransoft.woagent.common.exceptions.BusinessException;
import com.weiransoft.woagent.common.exceptions.ErrorCode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 冲突解决器
 * 负责检测、分析和解决资源更新任务之间的冲突
 */
@Component
public class ConflictResolver {

    private static final Logger log = LoggerFactory.getLogger(ConflictResolver.class);

    /**
     * JSON对象映射器
     */
    private final ObjectMapper objectMapper = new ObjectMapper();

    /**
     * 冲突类型
     */
    public enum ConflictType {
        /**
         * 无冲突
         */
        NO_CONFLICT,
        
        /**
         * 字段值冲突
         */
        FIELD_VALUE_CONFLICT,
        
        /**
         * 操作类型冲突
         */
        OPERATION_TYPE_CONFLICT,
        
        /**
         * 资源不存在冲突
         */
        RESOURCE_NOT_FOUND_CONFLICT,
        
        /**
         * 权限冲突
         */
        PERMISSION_CONFLICT,
        
        /**
         * 依赖冲突
         */
        DEPENDENCY_CONFLICT,
        
        /**
         * 未知冲突
         */
        UNKNOWN_CONFLICT
    }

    /**
     * 冲突解决策略
     */
    public enum ConflictResolutionStrategy {
        /**
         * 保留最新
         */
        KEEP_LATEST,
        
        /**
         * 保留最高优先级
         */
        KEEP_HIGHEST_PRIORITY,
        
        /**
         * 合并
         */
        MERGE,
        
        /**
         * 手动解决
         */
        MANUAL_RESOLUTION,
        
        /**
         * 拒绝所有
         */
        REJECT_ALL
    }

    /**
     * 冲突信息
     */
    public static class ConflictInfo {
        private String conflictId;
        private ConflictType conflictType;
        private String[] conflictTaskIds;
        private String resourceType;
        private String resourceId;
        private List<String> conflictFields;
        private String description;
        private String suggestedResolution;
        private ConflictResolutionStrategy recommendedStrategy;
        private Instant detectedAt;

        public ConflictInfo(String conflictId, ConflictType conflictType, 
                          String[] conflictTaskIds, String resourceType, String resourceId) {
            this.conflictId = conflictId;
            this.conflictType = conflictType;
            this.conflictTaskIds = conflictTaskIds;
            this.resourceType = resourceType;
            this.resourceId = resourceId;
            this.conflictFields = new ArrayList<>();
            this.detectedAt = Instant.now();
        }

        public String getConflictId() {
            return conflictId;
        }

        public void setConflictId(String conflictId) {
            this.conflictId = conflictId;
        }

        public ConflictType getConflictType() {
            return conflictType;
        }

        public void setConflictType(ConflictType conflictType) {
            this.conflictType = conflictType;
        }

        public String[] getConflictTaskIds() {
            return conflictTaskIds;
        }

        public void setConflictTaskIds(String[] conflictTaskIds) {
            this.conflictTaskIds = conflictTaskIds;
        }

        public String getResourceType() {
            return resourceType;
        }

        public void setResourceType(String resourceType) {
            this.resourceType = resourceType;
        }

        public String getResourceId() {
            return resourceId;
        }

        public void setResourceId(String resourceId) {
            this.resourceId = resourceId;
        }

        public List<String> getConflictFields() {
            return conflictFields;
        }

        public void setConflictFields(List<String> conflictFields) {
            this.conflictFields = conflictFields;
        }

        public String getDescription() {
            return description;
        }

        public void setDescription(String description) {
            this.description = description;
        }

        public String getSuggestedResolution() {
            return suggestedResolution;
        }

        public void setSuggestedResolution(String suggestedResolution) {
            this.suggestedResolution = suggestedResolution;
        }

        public ConflictResolutionStrategy getRecommendedStrategy() {
            return recommendedStrategy;
        }

        public void setRecommendedStrategy(ConflictResolutionStrategy recommendedStrategy) {
            this.recommendedStrategy = recommendedStrategy;
        }

        public Instant getDetectedAt() {
            return detectedAt;
        }

        public void setDetectedAt(Instant detectedAt) {
            this.detectedAt = detectedAt;
        }

        @Override
        public String toString() {
            return "ConflictInfo{" +
                    "conflictId='" + conflictId + '\'' +
                    ", conflictType=" + conflictType +
                    ", conflictTaskIds=" + Arrays.toString(conflictTaskIds) +
                    ", resourceType='" + resourceType + '\'' +
                    ", resourceId='" + resourceId + '\'' +
                    ", conflictFields=" + conflictFields +
                    ", recommendedStrategy=" + recommendedStrategy +
                    '}';
        }
    }

    /**
     * 冲突解决结果
     */
    public static class ConflictResolutionResult {
        private boolean success;
        private String resolvedData;
        private String[] resolvedTaskIds;
        private String[] rejectedTaskIds;
        private ConflictResolutionStrategy strategy;
        private String message;

        public ConflictResolutionResult(boolean success, ConflictResolutionStrategy strategy, String message) {
            this.success = success;
            this.strategy = strategy;
            this.message = message;
        }

        public boolean isSuccess() {
            return success;
        }

        public void setSuccess(boolean success) {
            this.success = success;
        }

        public String getResolvedData() {
            return resolvedData;
        }

        public void setResolvedData(String resolvedData) {
            this.resolvedData = resolvedData;
        }

        public String[] getResolvedTaskIds() {
            return resolvedTaskIds;
        }

        public void setResolvedTaskIds(String[] resolvedTaskIds) {
            this.resolvedTaskIds = resolvedTaskIds;
        }

        public String[] getRejectedTaskIds() {
            return rejectedTaskIds;
        }

        public void setRejectedTaskIds(String[] rejectedTaskIds) {
            this.rejectedTaskIds = rejectedTaskIds;
        }

        public ConflictResolutionStrategy getStrategy() {
            return strategy;
        }

        public void setStrategy(ConflictResolutionStrategy strategy) {
            this.strategy = strategy;
        }

        public String getMessage() {
            return message;
        }

        public void setMessage(String message) {
            this.message = message;
        }

        @Override
        public String toString() {
            return "ConflictResolutionResult{" +
                    "success=" + success +
                    ", strategy=" + strategy +
                    ", message='" + message + '\'' +
                    '}';
        }
    }

    /**
     * 检测冲突
     * 
     * @param tasks 任务列表
     * @return 冲突信息
     */
    public Mono<ConflictInfo> detectConflict(List<ResourceUpdateTask> tasks) {
        return Mono.fromCallable(() -> {
            if (tasks == null || tasks.isEmpty()) {
                throw new BusinessException(ErrorCode.INVALID_PARAMETER, "任务列表不能为空");
            }

            if (tasks.size() == 1) {
                // 只有一个任务，无冲突
                return new ConflictInfo(generateConflictId(), ConflictType.NO_CONFLICT,
                    new String[]{tasks.get(0).getId()},
                    tasks.get(0).getResourceType(),
                    tasks.get(0).getResourceId());
            }

            // 检查是否是同一资源
            if (!isSameResource(tasks)) {
                ConflictInfo conflict = new ConflictInfo(generateConflictId(), 
                    ConflictType.RESOURCE_NOT_FOUND_CONFLICT,
                    tasks.stream().map(ResourceUpdateTask::getId).toArray(String[]::new),
                    tasks.get(0).getResourceType(),
                    tasks.get(0).getResourceId());
                conflict.setDescription("任务不是针对同一资源");
                conflict.setRecommendedStrategy(ConflictResolutionStrategy.REJECT_ALL);
                return conflict;
            }

            // 检查操作类型冲突
            ConflictType operationConflict = detectOperationTypeConflict(tasks);
            if (operationConflict != ConflictType.NO_CONFLICT) {
                ConflictInfo conflict = new ConflictInfo(generateConflictId(), 
                    operationConflict,
                    tasks.stream().map(ResourceUpdateTask::getId).toArray(String[]::new),
                    tasks.get(0).getResourceType(),
                    tasks.get(0).getResourceId());
                conflict.setDescription("操作类型冲突");
                conflict.setRecommendedStrategy(ConflictResolutionStrategy.MANUAL_RESOLUTION);
                return conflict;
            }

            // 检测字段值冲突
            List<String> conflictFields = detectFieldValueConflicts(tasks);
            if (!conflictFields.isEmpty()) {
                ConflictInfo conflict = new ConflictInfo(generateConflictId(), 
                    ConflictType.FIELD_VALUE_CONFLICT,
                    tasks.stream().map(ResourceUpdateTask::getId).toArray(String[]::new),
                    tasks.get(0).getResourceType(),
                    tasks.get(0).getResourceId());
                conflict.setConflictFields(conflictFields);
                conflict.setDescription("字段值冲突: " + String.join(", ", conflictFields));
                
                // 根据冲突字段数量推荐策略
                if (conflictFields.size() <= 2) {
                    conflict.setRecommendedStrategy(ConflictResolutionStrategy.MERGE);
                    conflict.setSuggestedResolution("使用智能合并策略");
                } else if (conflictFields.size() <= 5) {
                    conflict.setRecommendedStrategy(ConflictResolutionStrategy.KEEP_LATEST);
                    conflict.setSuggestedResolution("保留最新的任务");
                } else {
                    conflict.setRecommendedStrategy(ConflictResolutionStrategy.MANUAL_RESOLUTION);
                    conflict.setSuggestedResolution("需要手动解决冲突");
                }
                
                return conflict;
            }

            // 无冲突
            ConflictInfo noConflict = new ConflictInfo(generateConflictId(), 
                ConflictType.NO_CONFLICT,
                tasks.stream().map(ResourceUpdateTask::getId).toArray(String[]::new),
                tasks.get(0).getResourceType(),
                tasks.get(0).getResourceId());
            noConflict.setDescription("无冲突");
            noConflict.setRecommendedStrategy(ConflictResolutionStrategy.MERGE);
            return noConflict;
        });
    }

    /**
     * 解决冲突
     * 
     * @param conflict 冲突信息
     * @param tasks 任务列表
     * @param strategy 解决策略
     * @return 解决结果
     */
    public Mono<ConflictResolutionResult> resolveConflict(ConflictInfo conflict, 
                                                      List<ResourceUpdateTask> tasks, 
                                                      ConflictResolutionStrategy strategy) {
        return Mono.fromCallable(() -> {
            if (conflict.getConflictType() == ConflictType.NO_CONFLICT) {
                // 无冲突，直接合并
                return resolveNoConflict(tasks, strategy);
            }

            switch (strategy) {
                case KEEP_LATEST:
                    return resolveByKeepingLatest(tasks);
                case KEEP_HIGHEST_PRIORITY:
                    return resolveByKeepingHighestPriority(tasks);
                case MERGE:
                    return resolveByMerging(tasks);
                case MANUAL_RESOLUTION:
                    return createManualResolutionRequest(conflict);
                case REJECT_ALL:
                    return resolveByRejectingAll(tasks);
                default:
                    throw new BusinessException(ErrorCode.INVALID_PARAMETER, "不支持的冲突解决策略: " + strategy);
            }
        });
    }

    /**
     * 自动选择解决策略
     * 
     * @param conflict 冲突信息
     * @return 解决策略
     */
    public Mono<ConflictResolutionStrategy> selectResolutionStrategy(ConflictInfo conflict) {
        return Mono.fromCallable(() -> {
            if (conflict.getRecommendedStrategy() != null) {
                return conflict.getRecommendedStrategy();
            }

            // 根据冲突类型选择策略
            switch (conflict.getConflictType()) {
                case NO_CONFLICT:
                    return ConflictResolutionStrategy.MERGE;
                case FIELD_VALUE_CONFLICT:
                    if (conflict.getConflictFields() != null && 
                        conflict.getConflictFields().size() <= 3) {
                        return ConflictResolutionStrategy.MERGE;
                    } else if (conflict.getConflictFields() != null && 
                               conflict.getConflictFields().size() <= 5) {
                        return ConflictResolutionStrategy.KEEP_LATEST;
                    } else {
                        return ConflictResolutionStrategy.MANUAL_RESOLUTION;
                    }
                case OPERATION_TYPE_CONFLICT:
                case RESOURCE_NOT_FOUND_CONFLICT:
                case PERMISSION_CONFLICT:
                case DEPENDENCY_CONFLICT:
                    return ConflictResolutionStrategy.MANUAL_RESOLUTION;
                case UNKNOWN_CONFLICT:
                default:
                    return ConflictResolutionStrategy.MANUAL_RESOLUTION;
            }
        });
    }

    /**
     * 检查是否是同一资源
     */
    private boolean isSameResource(List<ResourceUpdateTask> tasks) {
        if (tasks.isEmpty()) {
            return true;
        }

        ResourceUpdateTask first = tasks.get(0);
        String resourceType = first.getResourceType();
        String resourceId = first.getResourceId();

        return tasks.stream()
            .allMatch(task -> 
                resourceType.equals(task.getResourceType()) && 
                resourceId.equals(task.getResourceId()));
    }

    /**
     * 检测操作类型冲突
     */
    private ConflictType detectOperationTypeConflict(List<ResourceUpdateTask> tasks) {
        Set<String> operationTypes = tasks.stream()
            .map(ResourceUpdateTask::getOperationType)
            .collect(Collectors.toSet());

        // 如果有删除操作，只能有一个任务
        if (operationTypes.contains("DELETE")) {
            return ConflictType.OPERATION_TYPE_CONFLICT;
        }

        // 创建和更新操作可以共存
        return ConflictType.NO_CONFLICT;
    }

    /**
     * 检测字段值冲突
     */
    private List<String> detectFieldValueConflicts(List<ResourceUpdateTask> tasks) {
        try {
            // 解析所有任务的数据
            List<Map<String, Object>> dataList = new ArrayList<>();
            for (ResourceUpdateTask task : tasks) {
                if (task.getResourceData() != null && !task.getResourceData().isEmpty()) {
                    @SuppressWarnings("unchecked")
                    Map<String, Object> data = (Map<String, Object>) objectMapper.readValue(task.getResourceData(), Map.class);
                    dataList.add(data);
                }
            }

            // 检测冲突字段
            List<String> conflictFields = new ArrayList<>();
            if (dataList.isEmpty()) {
                return conflictFields;
            }

            Map<String, Object> firstData = dataList.get(0);

            for (Map.Entry<String, Object> entry : firstData.entrySet()) {
                String field = entry.getKey();
                Object firstValue = entry.getValue();

                // 检查其他任务中该字段的值是否相同
                for (int i = 1; i < dataList.size(); i++) {
                    Map<String, Object> data = dataList.get(i);
                    Object value = data.get(field);
                    
                    if (!Objects.equals(firstValue, value)) {
                        conflictFields.add(field);
                        break;
                    }
                }
            }

            return conflictFields;

        } catch (Exception e) {
            log.error("检测字段值冲突失败", e);
            return Collections.emptyList();
        }
    }

    /**
     * 解决无冲突
     */
    @SuppressWarnings("unchecked")
    private ConflictResolutionResult resolveNoConflict(List<ResourceUpdateTask> tasks, 
                                                   ConflictResolutionStrategy strategy) {
        try {
            // 合并所有任务
            Map<String, Object> mergedData = new LinkedHashMap<>();
            for (ResourceUpdateTask task : tasks) {
                if (task.getResourceData() != null && !task.getResourceData().isEmpty()) {
                    Map<String, Object> data = objectMapper.readValue(task.getResourceData(), Map.class);
                    mergedData.putAll(data);
                }
            }

            String mergedJson = objectMapper.writeValueAsString(mergedData);
            String[] taskIds = tasks.stream().map(ResourceUpdateTask::getId).toArray(String[]::new);

            ConflictResolutionResult result = new ConflictResolutionResult(true, strategy, "无冲突，成功合并");
            result.setResolvedData(mergedJson);
            result.setResolvedTaskIds(taskIds);
            return result;

        } catch (Exception e) {
            log.error("解决无冲突失败", e);
            return new ConflictResolutionResult(false, strategy, "合并失败: " + e.getMessage());
        }
    }

    /**
     * 通过保留最新解决
     */
    private ConflictResolutionResult resolveByKeepingLatest(List<ResourceUpdateTask> tasks) {
        ResourceUpdateTask latest = tasks.stream()
            .max(Comparator.comparing(ResourceUpdateTask::getCreatedAt))
            .orElseThrow();

        String[] taskIds = tasks.stream().map(ResourceUpdateTask::getId).toArray(String[]::new);

        ConflictResolutionResult result = new ConflictResolutionResult(
            true, ConflictResolutionStrategy.KEEP_LATEST, 
            "保留最新任务: " + latest.getId());
        result.setResolvedData(latest.getResourceData());
        result.setResolvedTaskIds(new String[]{latest.getId()});
        result.setRejectedTaskIds(Arrays.stream(taskIds)
            .filter(id -> !id.equals(latest.getId()))
            .toArray(String[]::new));
        return result;
    }

    /**
     * 通过保留最高优先级解决
     */
    private ConflictResolutionResult resolveByKeepingHighestPriority(List<ResourceUpdateTask> tasks) {
        ResourceUpdateTask highestPriority = tasks.stream()
            .max(Comparator.comparing(ResourceUpdateTask::getPriority))
            .orElseThrow();

        String[] taskIds = tasks.stream().map(ResourceUpdateTask::getId).toArray(String[]::new);

        ConflictResolutionResult result = new ConflictResolutionResult(
            true, ConflictResolutionStrategy.KEEP_HIGHEST_PRIORITY, 
            "保留最高优先级任务: " + highestPriority.getId());
        result.setResolvedData(highestPriority.getResourceData());
        result.setResolvedTaskIds(new String[]{highestPriority.getId()});
        result.setRejectedTaskIds(Arrays.stream(taskIds)
            .filter(id -> !id.equals(highestPriority.getId()))
            .toArray(String[]::new));
        return result;
    }

    /**
     * 通过合并解决
     */
    @SuppressWarnings("unchecked")
    private ConflictResolutionResult resolveByMerging(List<ResourceUpdateTask> tasks) {
        try {
            // 智能合并
            Map<String, Object> mergedData = new LinkedHashMap<>();
            Map<String, Integer> fieldPriority = new HashMap<>();

            for (ResourceUpdateTask task : tasks) {
                if (task.getResourceData() != null && !task.getResourceData().isEmpty()) {
                    Map<String, Object> data = objectMapper.readValue(task.getResourceData(), Map.class);
                    int priority = task.getPriority() != null ? task.getPriority() : 0;

                    for (Map.Entry<String, Object> entry : data.entrySet()) {
                        String field = entry.getKey();
                        // 如果字段不存在，或者当前任务优先级更高，则更新
                        if (!mergedData.containsKey(field) || 
                            fieldPriority.getOrDefault(field, 0) < priority) {
                            mergedData.put(field, entry.getValue());
                            fieldPriority.put(field, priority);
                        }
                    }
                }
            }

            String mergedJson = objectMapper.writeValueAsString(mergedData);
            String[] taskIds = tasks.stream().map(ResourceUpdateTask::getId).toArray(String[]::new);

            ConflictResolutionResult result = new ConflictResolutionResult(
                true, ConflictResolutionStrategy.MERGE, "智能合并完成");
            result.setResolvedData(mergedJson);
            result.setResolvedTaskIds(taskIds);
            return result;

        } catch (Exception e) {
            log.error("通过合并解决冲突失败", e);
            return new ConflictResolutionResult(
                false, ConflictResolutionStrategy.MERGE, "合并失败: " + e.getMessage());
        }
    }

    /**
     * 创建手动解决请求
     */
    private ConflictResolutionResult createManualResolutionRequest(ConflictInfo conflict) {
        ConflictResolutionResult result = new ConflictResolutionResult(
            false, ConflictResolutionStrategy.MANUAL_RESOLUTION, 
            "需要手动解决冲突");
        result.setResolvedTaskIds(conflict.getConflictTaskIds());
        return result;
    }

    /**
     * 通过拒绝所有解决
     */
    private ConflictResolutionResult resolveByRejectingAll(List<ResourceUpdateTask> tasks) {
        String[] taskIds = tasks.stream().map(ResourceUpdateTask::getId).toArray(String[]::new);

        ConflictResolutionResult result = new ConflictResolutionResult(
            true, ConflictResolutionStrategy.REJECT_ALL, "拒绝所有冲突任务");
        result.setRejectedTaskIds(taskIds);
        return result;
    }

    /**
     * 生成冲突ID
     */
    private String generateConflictId() {
        return "conflict-" + System.currentTimeMillis() + "-" + 
               UUID.randomUUID().toString().substring(0, 8);
    }
}